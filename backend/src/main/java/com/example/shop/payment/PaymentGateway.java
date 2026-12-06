package com.example.shop.payment;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** The Stripe calls the shop makes. Implementations throw AppException(PAYMENT_PROVIDER_ERROR) when Stripe fails. */
public interface PaymentGateway {

    record CheckoutLine(String name, String imageUrl, long unitAmountCents, int quantity) {
    }

    record CheckoutRequest(
            UUID orderId, String customerId, String currency, List<CheckoutLine> lines, String successUrl, String cancelUrl,
            Instant expiresAt) {
    }

    record CheckoutSession(String id, String url) {
    }

    /** A Stripe refund: its id, Stripe status, and our refund id from its metadata (null for dashboard refunds). */
    record RefundState(String id, String status, UUID refundId) {
    }

    record SavedCard(String id, String brand, String last4, long expMonth, long expYear) {
    }

    String createCustomer(UUID userId, String email, String name);

    List<SavedCard> listCards(String customerId);

    /** Returns the SetupIntent's client secret. */
    String createSetupIntent(String customerId);

    /** Returns false when the payment method doesn't exist or belongs to another customer. */
    boolean detachCard(String customerId, String paymentMethodId);

    CheckoutSession createCheckoutSession(CheckoutRequest request);

    /** Closes an unpaid session. Returns false when its payment already completed, so it can no longer be closed. */
    boolean expireCheckoutSession(String sessionId);

    /** Returns the Stripe refund id. */
    String createRefund(String paymentIntentId, long amountCents, UUID refundId);

    List<RefundState> listRefunds(String chargeId);

    void refundInFull(String paymentIntentId);
}
