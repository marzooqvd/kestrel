package com.example.shop.order;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

public final class OrderDtos {
    private OrderDtos() {
    }

    public record OrderSummary(
            UUID id, long number, OrderStatus status, long totalCents, String currency, int itemCount,
            String customerEmail, Instant createdAt) {
        public static OrderSummary of(Order o) {
            return new OrderSummary(o.getId(), o.getNumber(), o.getStatus(), o.getTotalCents(), o.getCurrency(),
                    o.itemCount(), o.getCustomer().getEmail(), o.getCreatedAt());
        }
    }

    public record Item(UUID productId, String productName, String imageUrl, long unitPriceCents, int quantity) {
    }

    public record RefundResponse(UUID id, long amountCents, Refund.Status status, String reason, boolean restock, Instant createdAt) {
        public static RefundResponse of(Refund r) {
            return new RefundResponse(r.getId(), r.getAmountCents(), r.getStatus(), r.getReason(), r.isRestock(), r.getCreatedAt());
        }
    }

    public record CustomerRef(UUID id, String email, String firstName, String lastName) {
    }

    public record OrderDetail(
            @JsonUnwrapped OrderSummary summary, List<Item> items, long subtotalCents, long refundedCents,
            Address shippingAddress, Instant paidAt, List<RefundResponse> refunds, CustomerRef customer, long refundableCents,
            List<OrderStatus> allowedTransitions, boolean restocked) {
        public static OrderDetail of(Order o) {
            Customer c = o.getCustomer();
            return new OrderDetail(OrderSummary.of(o),
                    o.getItems().stream().map(i -> new Item(i.getProductId(), i.getProductName(), i.getImageUrl(),
                            i.getUnitPriceCents(), i.getQuantity())).toList(),
                    o.getSubtotalCents(), o.getRefundedCents(), o.getShippingAddress(), o.getPaidAt(),
                    o.getRefunds().stream().map(RefundResponse::of).toList(),
                    new CustomerRef(c.getId(), c.getEmail(), c.getFirstName(), c.getLastName()),
                    o.refundableCents(), o.getStatus().manualTransitions(), o.getRestockedAt() != null);
        }
    }

    public record CheckoutResponse(UUID orderId, String checkoutUrl) {
    }
}
