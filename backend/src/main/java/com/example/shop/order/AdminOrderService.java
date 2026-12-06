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
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminOrderService {
    private final OrderRepository orders;
    private final RefundRepository refunds;
    private final PaymentGateway gateway;
    private final TransactionTemplate tx;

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

    /** A cancelled unpaid order also expires its Stripe session, so the customer can no longer pay it. */
    public OrderDetail changeStatus(UUID id, OrderStatus target) {
        record Changed(OrderDetail detail, String sessionToExpire) {
        }
        Changed changed = tx.execute(s -> {
            Order order = orders.lockById(id).orElseThrow(() -> notFound());
            order.moveManuallyTo(target);
            return new Changed(OrderDetail.of(order), target == OrderStatus.CANCELLED ? order.getStripeCheckoutSessionId() : null);
        });
        if (changed.sessionToExpire() != null) {
            try {
                gateway.expireCheckoutSession(changed.sessionToExpire());
            } catch (AppException e) {
                log.warn("Could not expire checkout session {} of cancelled order {}", changed.sessionToExpire(), id);
            }
        }
        return changed.detail();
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
