package com.example.shop.order;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "refunds")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Refund {
    public enum Status {
        PENDING, SUCCEEDED, FAILED
    }

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id")
    private Order order;

    private long amountCents;
    private String reason;

    @Enumerated(EnumType.STRING)
    private Status status = Status.PENDING;

    private boolean restock;

    private String stripeRefundId;
    private UUID createdBy;

    @CreationTimestamp
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;

    Refund(Order order, long amountCents, String reason, boolean restock, UUID createdBy) {
        this.order = order;
        this.amountCents = amountCents;
        this.reason = reason;
        this.restock = restock;
        this.createdBy = createdBy;
    }

    void linkStripeRefund(String stripeRefundId) {
        this.stripeRefundId = stripeRefundId;
    }

    void settle(Status outcome) {
        this.status = outcome;
    }
}
