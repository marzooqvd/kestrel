package com.example.shop.admin;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.shop.catalog.CatalogDtos.ProductSummary;
import com.example.shop.catalog.Product;
import com.example.shop.catalog.ProductRepository;
import com.example.shop.catalog.ProductService;
import com.example.shop.order.OrderDtos.OrderSummary;
import com.example.shop.order.OrderRepository;
import com.example.shop.order.OrderStatus;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class StatsService {
    private final JdbcClient jdbc;
    private final OrderRepository orders;
    private final ProductRepository products;
    private final ProductService productService;

    public record DayRevenue(LocalDate date, long revenueCents) {
    }

    public record Stats(
            long revenueCents, long ordersCount, long paidOrdersCount, long customersCount, List<DayRevenue> revenueByDay,
            List<OrderSummary> recentOrders, List<ProductSummary> lowStock) {
    }

    /** Revenue is captured money minus refunds, bucketed by the UTC day it was paid. */
    @Transactional(readOnly = true)
    public Stats stats() {
        List<String> paid = OrderStatus.PAID_STATUSES.stream().map(Enum::name).toList();
        long revenue = jdbc.sql("SELECT COALESCE(SUM(total_cents - refunded_cents), 0) FROM orders WHERE status IN (:paid)")
                .param("paid", paid).query(Long.class).single();
        long ordersCount = jdbc.sql("SELECT COUNT(*) FROM orders").query(Long.class).single();
        long paidCount = jdbc.sql("SELECT COUNT(*) FROM orders WHERE status IN (:paid)").param("paid", paid).query(Long.class).single();
        long customers = jdbc.sql("SELECT COUNT(*) FROM users WHERE role = 'CUSTOMER' AND deleted_at IS NULL")
                .query(Long.class).single();
        List<DayRevenue> byDay = jdbc.sql("""
                SELECT d::date AS day, COALESCE(SUM(o.total_cents - o.refunded_cents), 0) AS revenue
                FROM generate_series((now() AT TIME ZONE 'UTC')::date - 29, (now() AT TIME ZONE 'UTC')::date, interval '1 day') d
                LEFT JOIN orders o ON (o.paid_at AT TIME ZONE 'UTC')::date = d::date AND o.status IN (:paid)
                GROUP BY d ORDER BY d""")
                .param("paid", paid)
                .query((rs, n) -> new DayRevenue(rs.getObject("day", LocalDate.class), rs.getLong("revenue")))
                .list();
        List<OrderSummary> recent = orders.findAll(PageRequest.of(0, 8, Sort.by(Sort.Order.desc("createdAt"))))
                .map(OrderSummary::of).getContent();
        List<ProductSummary> lowStock = productService.summaries(
                products.findByActiveTrueAndStockLessThanEqualOrderByStockAscNameAsc(Product.LOW_STOCK_THRESHOLD));
        return new Stats(revenue, ordersCount, paidCount, customers, byDay, recent, lowStock);
    }
}
