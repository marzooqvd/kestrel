package com.example.shop.order;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import com.example.shop.common.exception.AppException;
import com.example.shop.common.exception.ErrorCode;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * An order and its status changes. Each transition method checks the current status first and reports whether it
 * changed anything, so a replayed or late webhook converges instead of applying twice.
 */
@Entity(name = "ShopOrder")
@Table(name = "orders")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Order {
    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Generated
    @Column(insertable = false, updatable = false)
    private Long number;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private Customer customer;

    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 3)
    private String currency;

    private long subtotalCents;
    private long totalCents;
    private long refundedCents;
    private String stripeCheckoutSessionId;
    private String stripePaymentIntentId;

    @JdbcTypeCode(SqlTypes.JSON)
    private Address shippingAddress;

    private Instant paidAt;

    @CreationTimestamp
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL)
    @OrderBy("id")
    private List<OrderItem> items = new ArrayList<>();

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL)
    @OrderBy("createdAt")
    private List<Refund> refunds = new ArrayList<>();

    public static Order place(Customer customer, String currency, List<OrderItem> items) {
        Order order = new Order();
        order.customer = customer;
        order.status = OrderStatus.PENDING_PAYMENT;
        order.currency = currency;
        order.subtotalCents = items.stream().mapToLong(i -> i.getUnitPriceCents() * i.getQuantity()).sum();
        order.totalCents = order.subtotalCents;
        items.forEach(item -> item.attachTo(order));
        order.items.addAll(items);
        return order;
    }

    public int itemCount() {
        return items.stream().mapToInt(OrderItem::getQuantity).sum();
    }

    void attachCheckoutSession(String sessionId) {
        this.stripeCheckoutSessionId = sessionId;
    }

    boolean markPaid(String paymentIntentId, Address shipping) {
        if (status != OrderStatus.PENDING_PAYMENT) {
            return false;
        }
        status = OrderStatus.PAID;
        paidAt = Instant.now();
        stripePaymentIntentId = paymentIntentId;
        shippingAddress = shipping;
        return true;
    }

    boolean cancelUnpaid() {
        if (status != OrderStatus.PENDING_PAYMENT) {
            return false;
        }
        status = OrderStatus.CANCELLED;
        return true;
    }

    void moveManuallyTo(OrderStatus target) {
        if (!status.canMoveManuallyTo(target)) {
            throw new AppException(ErrorCode.INVALID_STATUS_TRANSITION, status, target);
        }
        status = target;
    }

    /** Pending refunds count against the balance so two quick requests can't refund more than was paid. */
    Refund requestRefund(long amountCents, String reason, UUID requestedBy) {
        if (!status.isRefundable() || stripePaymentIntentId == null) {
            throw new AppException(ErrorCode.REFUND_NOT_ALLOWED, "A " + status + " order can't be refunded");
        }
        long pending = refunds.stream().filter(r -> r.getStatus() == Refund.Status.PENDING).mapToLong(Refund::getAmountCents).sum();
        long available = totalCents - refundedCents - pending;
        if (amountCents > available) {
            throw new AppException(ErrorCode.REFUND_NOT_ALLOWED, "At most " + available + " can be refunded");
        }
        Refund refund = new Refund(this, amountCents, reason, requestedBy);
        refunds.add(refund);
        return refund;
    }

    /** Stripe is the source of truth: a refund we marked FAILED after an ambiguous error still counts if Stripe made it. */
    boolean settleRefund(Refund refund, Refund.Status outcome) {
        if (outcome == Refund.Status.PENDING || refund.getStatus() == outcome || refund.getStatus() == Refund.Status.SUCCEEDED) {
            return false;
        }
        refund.settle(outcome);
        if (outcome == Refund.Status.SUCCEEDED) {
            refundedCents = Math.min(totalCents, refundedCents + refund.getAmountCents());
            status = refundedCents == totalCents ? OrderStatus.REFUNDED : OrderStatus.PARTIALLY_REFUNDED;
        }
        return true;
    }
}
