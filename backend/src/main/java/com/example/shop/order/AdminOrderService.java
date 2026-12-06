package com.example.shop.order;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.hibernate.query.criteria.HibernateCriteriaBuilder;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.shop.common.exception.AppException;
import com.example.shop.common.exception.ErrorCode;
import com.example.shop.common.web.PageResponse;
import com.example.shop.order.OrderDtos.OrderDetail;
import com.example.shop.order.OrderDtos.OrderSummary;
import com.example.shop.order.OrderDtos.RefundResponse;
import com.example.shop.payment.PaymentGateway;

import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AdminOrderService {
    private final OrderRepository orders;
    private final RefundRepository refunds;
    private final PaymentGateway gateway;
    private final TransactionTemplate tx;
    private final StockReservations reservations;

    @Transactional(readOnly = true)
    public PageResponse<OrderSummary> list(OrderStatus status, String q, Integer page, Integer size) {
        Specification<Order> spec = (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            if (status != null) {
                where.add(cb.equal(root.get("status"), status));
            }
            if (q != null && !q.isBlank()) {
                String term = q.trim();
                String pattern = "%" + term.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
                Predicate byEmail = ((HibernateCriteriaBuilder) cb).ilike(root.join("customer").get("email"), pattern, '\\');
                String digits = term.startsWith("#") ? term.substring(1) : term;
                where.add(digits.matches("\\d{1,18}") ? cb.or(byEmail, cb.equal(root.get("number"), Long.parseLong(digits))) : byEmail);
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
        var result = orders.findAll(spec, PageResponse.pageable(page, size, 20, OrderService.NEWEST));
        return PageResponse.of(result, list -> list.stream().map(OrderSummary::of).toList());
    }

    @Transactional(readOnly = true)
    public OrderDetail get(UUID id) {
        return orders.findById(id).map(OrderDetail::of).orElseThrow(() -> notFound());
    }

    /**
     * Cancelling expires the Stripe session first: Stripe refuses once the customer has paid, so a payment racing
     * the cancel is rejected here instead of landing on a cancelled order.
     */
    public OrderDetail changeStatus(UUID id, OrderStatus target) {
        if (target == OrderStatus.CANCELLED) {
            Order current = tx.execute(s -> orders.findById(id).orElseThrow(() -> notFound()));
            if (!current.getStatus().canMoveManuallyTo(target)) {
                throw new AppException(ErrorCode.INVALID_STATUS_TRANSITION, current.getStatus(), target);
            }
            String sessionId = current.getStripeCheckoutSessionId();
            if (sessionId != null && !gateway.expireCheckoutSession(sessionId)) {
                throw new AppException(ErrorCode.INVALID_STATUS_TRANSITION, "PAID", target);
            }
        }
        return tx.execute(s -> {
            Order order = orders.lockById(id).orElseThrow(() -> notFound());
            if (target != OrderStatus.CANCELLED) {
                order.moveManuallyTo(target);
            } else if (!reservations.cancelUnpaid(order) && order.getStatus() != OrderStatus.CANCELLED) {
                throw new AppException(ErrorCode.INVALID_STATUS_TRANSITION, order.getStatus(), target);
            }
            return OrderDetail.of(order);
        });
    }

    /**
     * The refund row is committed before Stripe is called, so a webhook that beats our own write can still match
     * it through the refund id in Stripe's metadata.
     */
    public RefundResponse refund(UUID orderId, long amountCents, String reason, UUID adminId) {
        record Requested(UUID refundId, String paymentIntentId) {
        }
        Requested requested = tx.execute(s -> {
            Order order = orders.lockById(orderId).orElseThrow(() -> notFound());
            Refund refund = refunds.save(order.requestRefund(amountCents, reason, adminId));
            return new Requested(refund.getId(), order.getStripePaymentIntentId());
        });
        try {
            String stripeRefundId = gateway.createRefund(requested.paymentIntentId(), amountCents, requested.refundId());
            tx.executeWithoutResult(s -> refunds.findById(requested.refundId()).orElseThrow().linkStripeRefund(stripeRefundId));
        } catch (AppException e) {
            tx.executeWithoutResult(s -> {
                Order order = orders.lockById(orderId).orElseThrow();
                order.getRefunds().stream().filter(r -> r.getId().equals(requested.refundId())).findFirst()
                        .ifPresent(r -> order.settleRefund(r, Refund.Status.FAILED));
            });
            throw e;
        }
        return tx.execute(s -> RefundResponse.of(refunds.findById(requested.refundId()).orElseThrow()));
    }

    private static AppException notFound() {
        return new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Order");
    }
}
