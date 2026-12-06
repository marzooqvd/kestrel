package com.example.shop.order;

import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.shop.common.exception.AppException;
import com.example.shop.payment.PaymentGateway;
import com.example.shop.payment.PaymentOutcomeUnknownException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
class RefundSender {
    private final OrderRepository orders;
    private final RefundRepository refunds;
    private final PaymentGateway gateway;
    private final TransactionTemplate tx;

    record Unsent(UUID orderId, UUID refundId, String paymentIntentId, long amountCents) {
        static Unsent of(Refund refund) {
            return new Unsent(refund.getOrder().getId(), refund.getId(), refund.getOrder().getStripePaymentIntentId(),
                    refund.getAmountCents());
        }
    }

    void send(Unsent refund) {
        try {
            String stripeRefundId = gateway.createRefund(refund.paymentIntentId(), refund.amountCents(), refund.refundId());
            underOrderLock(refund, (order, r) -> r.linkStripeRefund(stripeRefundId));
        } catch (PaymentOutcomeUnknownException e) {
            log.warn("Refund {} has no answer from Stripe yet; it stays pending and will be retried", refund.refundId());
        } catch (AppException e) {
            underOrderLock(refund, (order, r) -> order.settleRefund(r, Refund.Status.FAILED));
            throw e;
        }
    }

    @Scheduled(fixedDelayString = "${app.refund-retry-interval}", initialDelayString = "${app.refund-retry-interval}")
    void retryUnsent() {
        List<Unsent> unsent = tx.execute(s -> refunds.findByStatusAndStripeRefundIdIsNull(Refund.Status.PENDING).stream()
                .map(Unsent::of).toList());
        for (Unsent refund : unsent) {
            try {
                send(refund);
            } catch (RuntimeException e) {
                log.warn("Retrying refund {} failed: {}", refund.refundId(), e.getMessage());
            }
        }
    }

    private void underOrderLock(Unsent refund, BiConsumer<Order, Refund> change) {
        tx.executeWithoutResult(s -> {
            Order order = orders.lockById(refund.orderId()).orElseThrow();
            order.getRefunds().stream().filter(r -> r.getId().equals(refund.refundId())).findFirst()
                    .ifPresent(r -> change.accept(order, r));
        });
    }
}
