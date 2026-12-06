package com.example.shop;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.context.annotation.Primary;

import com.example.shop.common.exception.AppException;
import com.example.shop.common.exception.ErrorCode;
import com.example.shop.payment.PaymentGateway;
import com.example.shop.payment.PaymentOutcomeUnknownException;

/** Stands in for Stripe and records what the shop sent it. */
@Primary
public class FakePaymentGateway implements PaymentGateway {
    public final List<CheckoutRequest> checkouts = new CopyOnWriteArrayList<>();
    public final List<String> expiredSessions = new CopyOnWriteArrayList<>();
    public final List<CreatedRefund> createdRefunds = new CopyOnWriteArrayList<>();
    public final List<RefundAttempt> refundAttempts = new CopyOnWriteArrayList<>();
    public final List<String> refundedInFull = new CopyOnWriteArrayList<>();
    public final Map<String, List<RefundState>> refundsByCharge = new ConcurrentHashMap<>();
    public final Map<String, List<SavedCard>> cardsByCustomer = new ConcurrentHashMap<>();
    public volatile boolean failCheckout;
    public volatile RefundFailure refundFailure;
    public volatile boolean sessionsComplete;

    public record CreatedRefund(String stripeRefundId, String paymentIntentId, long amountCents, UUID refundId) {
    }

    public record RefundAttempt(String paymentIntentId, UUID refundId) {
    }

    public enum RefundFailure {
        REJECTED, TIMEOUT_AFTER_STRIPE_REFUNDED
    }

    @Override
    public String createCustomer(UUID userId, String email, String name) {
        return "cus_" + userId.toString().replace("-", "").substring(0, 14);
    }

    @Override
    public List<SavedCard> listCards(String customerId) {
        return List.copyOf(cardsByCustomer.getOrDefault(customerId, List.of()));
    }

    @Override
    public String createSetupIntent(String customerId) {
        return "seti_" + customerId + "_secret_test";
    }

    @Override
    public boolean detachCard(String customerId, String paymentMethodId) {
        List<SavedCard> cards = cardsByCustomer.getOrDefault(customerId, List.of());
        boolean owned = cards.stream().anyMatch(c -> c.id().equals(paymentMethodId));
        if (owned) {
            cardsByCustomer.put(customerId, cards.stream().filter(c -> !c.id().equals(paymentMethodId)).toList());
        }
        return owned;
    }

    @Override
    public CheckoutSession createCheckoutSession(CheckoutRequest request) {
        if (failCheckout) {
            throw new AppException(ErrorCode.PAYMENT_PROVIDER_ERROR);
        }
        checkouts.add(request);
        String id = "cs_test_" + UUID.randomUUID().toString().replace("-", "");
        return new CheckoutSession(id, "https://checkout.stripe.com/c/pay/" + id);
    }

    @Override
    public boolean expireCheckoutSession(String sessionId) {
        if (sessionsComplete) {
            return false;
        }
        expiredSessions.add(sessionId);
        return true;
    }

    @Override
    public synchronized String createRefund(String paymentIntentId, long amountCents, UUID refundId) {
        refundAttempts.add(new RefundAttempt(paymentIntentId, refundId));
        if (refundFailure == RefundFailure.REJECTED) {
            throw new AppException(ErrorCode.PAYMENT_PROVIDER_ERROR);
        }
        CreatedRefund refund = createdRefunds.stream().filter(r -> r.refundId().equals(refundId)).findFirst().orElseGet(() -> {
            CreatedRefund created = new CreatedRefund("re_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20),
                    paymentIntentId, amountCents, refundId);
            createdRefunds.add(created);
            return created;
        });
        if (refundFailure == RefundFailure.TIMEOUT_AFTER_STRIPE_REFUNDED) {
            throw new PaymentOutcomeUnknownException();
        }
        return refund.stripeRefundId();
    }

    @Override
    public void refundInFull(String paymentIntentId) {
        refundedInFull.add(paymentIntentId);
    }

    @Override
    public List<RefundState> listRefunds(String chargeId) {
        return refundsByCharge.getOrDefault(chargeId, List.of());
    }

    public CreatedRefund refundFor(UUID refundId) {
        return createdRefunds.stream().filter(r -> r.refundId().equals(refundId)).findFirst().orElseThrow();
    }

    public CheckoutRequest checkoutFor(UUID orderId) {
        return checkouts.stream().filter(c -> c.orderId().equals(orderId)).findFirst().orElseThrow();
    }
}
