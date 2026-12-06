package com.example.shop.payment;

import java.util.List;
import java.util.UUID;

/** The Stripe calls the shop makes. Implementations throw AppException(PAYMENT_PROVIDER_ERROR) when Stripe fails. */
public interface PaymentGateway {

    record CheckoutLine(String name, String imageUrl, long unitAmountCents, int quantity) {
    }

    record CheckoutRequest(
            UUID orderId, String customerId, String currency, List<CheckoutLine> lines, String successUrl, String cancelUrl) {
    }

    record CheckoutSession(String id, String url) {
    }

    String createCustomer(UUID userId, String email, String name);

    CheckoutSession createCheckoutSession(CheckoutRequest request);

    void expireCheckoutSession(String sessionId);
}
