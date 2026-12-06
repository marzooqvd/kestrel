package com.example.shop.cart;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.shop.catalog.CatalogDtos.ProductSummary;
import com.example.shop.catalog.Product;
import com.example.shop.catalog.ProductRepository;
import com.example.shop.catalog.ProductService;
import com.example.shop.common.exception.AppException;
import com.example.shop.common.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class WishlistService {
    private final JdbcClient jdbc;
    private final ProductRepository products;
    private final ProductService productService;

    /** Products still for sale, most recently added first. */
    @Transactional(readOnly = true)
    public List<ProductSummary> list(UUID userId) {
        List<UUID> ids = jdbc.sql("SELECT product_id FROM wishlist_items WHERE user_id = ? ORDER BY created_at DESC")
                .param(userId).query(UUID.class).list();
        Map<UUID, Product> byId = products.findAllById(ids).stream().filter(Product::isActive)
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        return productService.summaries(ids.stream().filter(byId::containsKey).map(byId::get).toList());
    }

    public void add(UUID userId, UUID productId) {
        if (!products.existsById(productId)) {
            throw new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Product");
        }
        jdbc.sql("INSERT INTO wishlist_items (user_id, product_id) VALUES (?, ?) ON CONFLICT DO NOTHING")
                .params(userId, productId).update();
    }

    public void remove(UUID userId, UUID productId) {
        jdbc.sql("DELETE FROM wishlist_items WHERE user_id = ? AND product_id = ?").params(userId, productId).update();
    }
}
