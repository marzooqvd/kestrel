package com.example.shop.order;

import java.util.Comparator;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.example.shop.common.exception.AppException;
import com.example.shop.common.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
class StockReservations {
    private final JdbcClient jdbc;

    void reserve(Order order) {
        order.getItems().stream().sorted(Comparator.comparing(OrderItem::getProductId)).forEach(item -> {
            int reserved = jdbc.sql("UPDATE products SET stock = stock - ?, updated_at = now() WHERE id = ? AND stock >= ?")
                    .params(item.getQuantity(), item.getProductId(), item.getQuantity())
                    .update();
            if (reserved == 0) {
                int left = jdbc.sql("SELECT stock FROM products WHERE id = ?").param(item.getProductId()).query(Integer.class).single();
                throw new AppException(ErrorCode.INSUFFICIENT_STOCK, left, item.getProductName());
            }
        });
    }

    boolean cancelUnpaid(Order order) {
        if (!order.cancelUnpaid()) {
            return false;
        }
        putBack(order);
        return true;
    }

    void returnRefunded(Order order, Refund refund) {
        if (refund.getStatus() == Refund.Status.SUCCEEDED && refund.isRestock() && order.markRestocked()) {
            putBack(order);
        }
    }

    private void putBack(Order order) {
        for (OrderItem item : order.getItems()) {
            jdbc.sql("UPDATE products SET stock = stock + ?, updated_at = now() WHERE id = ?")
                    .params(item.getQuantity(), item.getProductId())
                    .update();
        }
    }
}
