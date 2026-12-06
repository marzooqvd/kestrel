package com.example.shop.payment;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface PaymentGateway {

    record CheckoutLine(String name, String imageUrl, long unitAmountCents, int quantity) {
    }

    record CheckoutRequest(
            UUID orderId, String customerId, String currency, List<CheckoutLine> lines, String successUrl, String cancelUrl,
            Instant expiresAt) {
    }

    record CheckoutSession(String id, String url) {
    }

    record RefundState(String id, String status, UUID refundId) {
    }

    record SavedCard(String id, String brand, String last4, long expMonth, long expYear) {
    }

    String createCustomer(UUID userId, String email, String name);

    List<SavedCard> listCards(String customerId);

    String createSetupIntent(String customerId);

    boolean detachCard(String customerId, String paymentMethodId);

    CheckoutSession createCheckoutSession(CheckoutRequest request);

    boolean expireCheckoutSession(String sessionId);

    String createRefund(String paymentIntentId, long amountCents, UUID refundId);

    List<RefundState> listRefunds(String chargeId);

    void refundInFull(String paymentIntentId);
}
