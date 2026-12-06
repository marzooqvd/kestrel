package com.example.shop.order;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public enum OrderStatus {
    PENDING_PAYMENT, PAID, SHIPPED, DELIVERED, CANCELLED, PARTIALLY_REFUNDED, REFUNDED;

    private static final Map<OrderStatus, Set<OrderStatus>> MANUAL = Map.of(
            PENDING_PAYMENT, Set.of(CANCELLED),
            PAID, Set.of(SHIPPED),
            SHIPPED, Set.of(DELIVERED));

    public static final Set<OrderStatus> PAID_STATUSES = EnumSet.of(PAID, SHIPPED, DELIVERED, PARTIALLY_REFUNDED, REFUNDED);

    public boolean canMoveManuallyTo(OrderStatus target) {
        return MANUAL.getOrDefault(this, Set.of()).contains(target);
    }

    public List<OrderStatus> manualTransitions() {
        return Arrays.stream(values()).filter(this::canMoveManuallyTo).toList();
    }

    public boolean isRefundable() {
        return this == PAID || this == SHIPPED || this == DELIVERED || this == PARTIALLY_REFUNDED;
    }
}
