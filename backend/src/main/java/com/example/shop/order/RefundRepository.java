package com.example.shop.order;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RefundRepository extends JpaRepository<Refund, UUID> {

    /** Only the order id, so the caller can lock the order before loading the refund itself. */
    @Query("select r.order.id from Refund r where r.stripeRefundId = :stripeRefundId or r.id = :refundId")
    Optional<UUID> findOrderId(String stripeRefundId, UUID refundId);

    List<Refund> findByStatusAndStripeRefundIdIsNull(Refund.Status status);
}
