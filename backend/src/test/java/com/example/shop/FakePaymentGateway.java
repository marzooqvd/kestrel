package com.example.shop;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.context.annotation.Primary;

import com.example.shop.common.exception.AppException;
import com.example.shop.common.exception.ErrorCode;
import com.example.shop.payment.PaymentGateway;

/** Stands in for Stripe and records what the shop sent it. */
@Primary
public class FakePaymentGateway implements PaymentGateway {
    public final List<CheckoutRequest> checkouts = new CopyOnWriteArrayList<>();
    public final List<String> expiredSessions = new CopyOnWriteArrayList<>();
    public volatile boolean failCheckout;

    @Override
    public String createCustomer(UUID userId, String email, String name) {
        return "cus_" + userId.toString().replace("-", "").substring(0, 14);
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
    public void expireCheckoutSession(String sessionId) {
        expiredSessions.add(sessionId);
    }

    public CheckoutRequest checkoutFor(UUID orderId) {
        return checkouts.stream().filter(c -> c.orderId().equals(orderId)).findFirst().orElseThrow();
    }
}
