package com.example.shop.payment;

import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.example.shop.common.config.AppProperties;
import com.example.shop.common.exception.AppException;
import com.example.shop.common.exception.ErrorCode;
import com.stripe.StripeClient;
import com.stripe.exception.InvalidRequestException;
import com.stripe.exception.StripeException;
import com.stripe.model.PaymentMethod;
import com.stripe.net.RequestOptions;
import com.stripe.param.CustomerCreateParams;
import com.stripe.param.CustomerPaymentMethodListParams;
import com.stripe.param.SetupIntentCreateParams;
import com.stripe.param.RefundCreateParams;
import com.stripe.param.RefundListParams;
import com.stripe.param.checkout.SessionCreateParams;
import com.stripe.param.checkout.SessionCreateParams.LineItem;
import com.stripe.param.checkout.SessionCreateParams.LineItem.PriceData;
import com.stripe.param.checkout.SessionCreateParams.SavedPaymentMethodOptions;
import com.stripe.param.checkout.SessionCreateParams.SavedPaymentMethodOptions.AllowRedisplayFilter;
import com.stripe.param.checkout.SessionCreateParams.ShippingAddressCollection;
import com.stripe.param.checkout.SessionCreateParams.ShippingAddressCollection.AllowedCountry;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class StripePaymentGateway implements PaymentGateway {
    private static final List<AllowedCountry> SHIPPING_COUNTRIES = List.of(AllowedCountry.US, AllowedCountry.CA,
            AllowedCountry.GB, AllowedCountry.IE, AllowedCountry.DE, AllowedCountry.FR, AllowedCountry.NL,
            AllowedCountry.AU, AllowedCountry.AE, AllowedCountry.PK);

    private final StripeClient stripe;

    @Autowired
    public StripePaymentGateway(AppProperties props) {
        this(new StripeClient(props.stripe().secretKey()));
    }

    StripePaymentGateway(StripeClient stripe) {
        this.stripe = stripe;
    }

    @FunctionalInterface
    private interface StripeCall<T> {
        T run() throws StripeException;
    }

    private static <T> T call(String what, StripeCall<T> call) {
        try {
            return call.run();
        } catch (StripeException e) {
            log.error("Stripe {} failed: {} (request {})", what, e.getMessage(), e.getRequestId());
            throw rejected(e) ? new AppException(ErrorCode.PAYMENT_PROVIDER_ERROR) : new PaymentOutcomeUnknownException();
        }
    }

    private static boolean rejected(StripeException e) {
        Integer status = e.getStatusCode();
        return status != null && status >= 400 && status < 500 && status != 409;
    }

    private static RequestOptions idempotent(String key) {
        return RequestOptions.builder().setIdempotencyKey(key).build();
    }

    @Override
    public String createCustomer(UUID userId, String email, String name) {
        CustomerCreateParams params = CustomerCreateParams.builder()
                .setEmail(email).setName(name).putMetadata("userId", userId.toString()).build();
        // The idempotency key turns two racing first checkouts into one Stripe customer.
        return call("create customer", () -> stripe.v1().customers().create(params, idempotent("customer-" + userId)).getId());
    }

    @Override
    public List<SavedCard> listCards(String customerId) {
        CustomerPaymentMethodListParams params = CustomerPaymentMethodListParams.builder()
                .setType(CustomerPaymentMethodListParams.Type.CARD).setLimit(100L).build();
        return call("list cards", () -> stripe.v1().customers().paymentMethods().list(customerId, params).getData()).stream()
                .map(pm -> new SavedCard(pm.getId(), pm.getCard().getBrand(), pm.getCard().getLast4(),
                        pm.getCard().getExpMonth(), pm.getCard().getExpYear()))
                .toList();
    }

    @Override
    public String createSetupIntent(String customerId) {
        SetupIntentCreateParams params = SetupIntentCreateParams.builder()
                .setCustomer(customerId)
                .addAllowedPaymentMethodType(SetupIntentCreateParams.AllowedPaymentMethodType.CARD)
                .setUsage(SetupIntentCreateParams.Usage.OFF_SESSION)
                .build();
        return call("create setup intent", () -> stripe.v1().setupIntents().create(params).getClientSecret());
    }

    @Override
    public boolean detachCard(String customerId, String paymentMethodId) {
        PaymentMethod pm = call("retrieve payment method", () -> {
            try {
                return stripe.v1().paymentMethods().retrieve(paymentMethodId);
            } catch (InvalidRequestException e) {
                if ("resource_missing".equals(e.getCode())) {
                    return null;
                }
                throw e;
            }
        });
        if (pm == null || !customerId.equals(pm.getCustomer())) {
            return false;
        }
        call("detach card", () -> stripe.v1().paymentMethods().detach(paymentMethodId));
        return true;
    }

    @Override
    public CheckoutSession createCheckoutSession(CheckoutRequest request) {
        String orderId = request.orderId().toString();
        SessionCreateParams.Builder params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setCustomer(request.customerId())
                .setClientReferenceId(orderId)
                .putMetadata("orderId", orderId)
                .setPaymentIntentData(SessionCreateParams.PaymentIntentData.builder().putMetadata("orderId", orderId).build())
                .setShippingAddressCollection(ShippingAddressCollection.builder().addAllAllowedCountry(SHIPPING_COUNTRIES).build())
                .setAdaptivePricing(SessionCreateParams.AdaptivePricing.builder().setEnabled(false).build())
                .addAllowedPaymentMethodType(SessionCreateParams.AllowedPaymentMethodType.CARD)
                // Cards saved through a SetupIntent are "unspecified"; without this filter Checkout hides them.
                .setSavedPaymentMethodOptions(SavedPaymentMethodOptions.builder()
                        .addAllowRedisplayFilter(AllowRedisplayFilter.ALWAYS)
                        .addAllowRedisplayFilter(AllowRedisplayFilter.LIMITED)
                        .addAllowRedisplayFilter(AllowRedisplayFilter.UNSPECIFIED)
                        .build())
                .setSuccessUrl(request.successUrl())
                .setCancelUrl(request.cancelUrl())
                .setExpiresAt(request.expiresAt().getEpochSecond());
        for (CheckoutLine line : request.lines()) {
            PriceData.ProductData.Builder product = PriceData.ProductData.builder().setName(line.name());
            if (line.imageUrl() != null && line.imageUrl().startsWith("https://")) {
                product.addImage(line.imageUrl());
            }
            params.addLineItem(LineItem.builder()
                    .setQuantity((long) line.quantity())
                    .setPriceData(PriceData.builder()
                            .setCurrency(request.currency())
                            .setUnitAmount(line.unitAmountCents())
                            .setProductData(product.build())
                            .build())
                    .build());
        }
        var session = call("create checkout session",
                () -> stripe.v1().checkout().sessions().create(params.build(), idempotent("checkout-" + orderId)));
        return new CheckoutSession(session.getId(), session.getUrl());
    }

    @Override
    public boolean expireCheckoutSession(String sessionId) {
        return call("expire checkout session", () -> switch (stripe.v1().checkout().sessions().retrieve(sessionId).getStatus()) {
            case "complete" -> false;
            case "open" -> stripe.v1().checkout().sessions().expire(sessionId) != null;
            default -> true;
        });
    }

    @Override
    public String createRefund(String paymentIntentId, long amountCents, UUID refundId) {
        RefundCreateParams params = RefundCreateParams.builder()
                .setPaymentIntent(paymentIntentId)
                .setAmount(amountCents)
                .putMetadata("refundId", refundId.toString())
                .build();
        return call("create refund", () -> stripe.v1().refunds().create(params, idempotent("refund-" + refundId)).getId());
    }

    @Override
    public void refundInFull(String paymentIntentId) {
        RefundCreateParams params = RefundCreateParams.builder().setPaymentIntent(paymentIntentId).build();
        call("refund payment in full",
                () -> stripe.v1().refunds().create(params, idempotent("refund-in-full-" + paymentIntentId)));
    }

    @Override
    public List<RefundState> listRefunds(String chargeId) {
        RefundListParams params = RefundListParams.builder().setCharge(chargeId).setLimit(100L).build();
        return call("list refunds", () -> stripe.v1().refunds().list(params).getData()).stream()
                .map(r -> new RefundState(r.getId(), r.getStatus(), parseUuid(r.getMetadata().get("refundId"))))
                .toList();
    }

    private static UUID parseUuid(String value) {
        try {
            return value == null ? null : UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
