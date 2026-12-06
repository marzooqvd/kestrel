package com.example.shop.order;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.shop.cart.CartService;
import com.example.shop.common.exception.AppException;
import com.example.shop.common.exception.ErrorCode;
import com.example.shop.common.web.PageResponse;
import com.example.shop.order.OrderDtos.OrderDetail;
import com.example.shop.order.OrderDtos.OrderSummary;
import com.example.shop.payment.PaymentGateway;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class OrderService {
    static final Sort NEWEST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    private final OrderRepository orders;
    private final RefundRepository refunds;
    private final CartService cartService;
    private final StockReservations reservations;
    private final PaymentGateway gateway;

    @Transactional(readOnly = true)
    public PageResponse<OrderSummary> list(UUID userId, Integer page, Integer size) {
        var result = orders.findByCustomerId(userId, PageResponse.pageable(page, size, 20, NEWEST));
        return PageResponse.of(result, list -> list.stream().map(OrderSummary::of).toList());
    }

    @Transactional(readOnly = true)
    public List<OrderDetail> allDetails(UUID userId) {
        return orders.findByCustomerId(userId, Pageable.unpaged(NEWEST)).map(OrderDetail::of).getContent();
    }

    @Transactional(readOnly = true)
    public OrderDetail get(UUID userId, UUID orderId) {
        return orders.findByIdAndCustomerId(orderId, userId).map(OrderDetail::of)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Order"));
    }

    /** checkout.session.completed with payment_status paid. */
    public void completeCheckout(UUID orderId, String sessionId, String paymentIntentId, Address shipping) {
        Order order = lock(orderId, sessionId).orElse(null);
        if (order == null) {
            log.warn("Checkout session {} completed but no order matches (orderId {})", sessionId, orderId);
            return;
        }
        if (!order.markPaid(paymentIntentId, shipping)) {
            if (Objects.equals(order.getStripePaymentIntentId(), paymentIntentId)) {
                log.info("Order {} is already {}, ignoring payment of session {}", order.getNumber(), order.getStatus(), sessionId);
            } else {
                gateway.refundInFull(paymentIntentId);
                log.warn("Order {} is {}, so payment {} was refunded in full", order.getNumber(), order.getStatus(), paymentIntentId);
            }
            return;
        }
        cartService.clear(order.getCustomer().getId());
        log.info("Order {} paid", order.getNumber());
    }

    /** checkout.session.expired. */
    public void expireCheckout(UUID orderId, String sessionId) {
        lock(orderId, sessionId).ifPresentOrElse(
                order -> log.info("Order {} {} on session expiry", order.getNumber(),
                        reservations.cancelUnpaid(order) ? "cancelled" : "kept"),
                () -> log.warn("Checkout session {} expired but no order matches (orderId {})", sessionId, orderId));
    }

    /** refund.updated, or one refund of charge.refunded. Matches by Stripe id, else by our id in the metadata. */
    public void settleRefund(String stripeRefundId, UUID refundId, String stripeStatus) {
        Refund.Status outcome = switch (stripeStatus == null ? "" : stripeStatus) {
            case "succeeded" -> Refund.Status.SUCCEEDED;
            case "failed", "canceled" -> Refund.Status.FAILED;
            default -> Refund.Status.PENDING;
        };
        Order order = refunds.findOrderId(stripeRefundId, refundId).flatMap(orders::lockById).orElse(null);
        if (order == null) {
            log.info("Stripe refund {} matches no refund of ours", stripeRefundId);
            return;
        }
        Refund refund = order.getRefunds().stream()
                .filter(r -> stripeRefundId.equals(r.getStripeRefundId()) || r.getId().equals(refundId))
                .findFirst()
                .orElseThrow();
        if (refund.getStripeRefundId() == null) {
            refund.linkStripeRefund(stripeRefundId);
        }
        if (order.settleRefund(refund, outcome)) {
            log.info("Refund {} of order {} {}; order is {}", refund.getId(), order.getNumber(), outcome, order.getStatus());
        }
    }

    private Optional<Order> lock(UUID orderId, String sessionId) {
        return Optional.ofNullable(orderId).flatMap(orders::lockById)
                .or(() -> Optional.ofNullable(sessionId).flatMap(orders::lockByCheckoutSession));
    }
}
