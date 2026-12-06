package com.example.shop.cart;

import java.util.ArrayList;
import java.util.LinkedHashMap;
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

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class CartService {
    private final JdbcClient jdbc;
    private final ProductRepository products;
    private final ProductService productService;

    public record CartLine(ProductSummary product, int quantity, long lineTotalCents) {
    }

    public record Cart(List<CartLine> items, long subtotalCents, String currency, int itemCount) {
    }

    public record QuantityRequest(@NotNull @Min(0) Integer quantity) {
    }

    public record MergeItem(@NotNull UUID productId, @NotNull Integer quantity) {
    }

    public record MergeRequest(@NotNull List<@Valid @NotNull MergeItem> items) {
    }

    /** Lines whose product is still for sale, oldest first; currency is the products' own (all usd today). */
    @Transactional(readOnly = true)
    public Cart get(UUID userId) {
        Map<UUID, Integer> quantities = quantities(userId);
        Map<UUID, Product> byId = products.findAllById(quantities.keySet()).stream()
                .filter(Product::isActive)
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        List<Product> ordered = quantities.keySet().stream().filter(byId::containsKey).map(byId::get).toList();
        List<CartLine> lines = new ArrayList<>();
        List<ProductSummary> summaries = productService.summaries(ordered);
        for (int i = 0; i < ordered.size(); i++) {
            int quantity = quantities.get(ordered.get(i).getId());
            lines.add(new CartLine(summaries.get(i), quantity, quantity * ordered.get(i).getPriceCents()));
        }
        return new Cart(lines, lines.stream().mapToLong(CartLine::lineTotalCents).sum(),
                ordered.isEmpty() ? "usd" : ordered.getFirst().getCurrency(),
                lines.stream().mapToInt(CartLine::quantity).sum());
    }

    public Cart setQuantity(UUID userId, UUID productId, int quantity) {
        if (quantity == 0) {
            return remove(userId, productId);
        }
        Product product = activeProduct(productId);
        if (quantity > product.getStock()) {
            throw new AppException(ErrorCode.INSUFFICIENT_STOCK, product.getStock(), product.getName());
        }
        upsert(userId, productId, quantity);
        return get(userId);
    }

    public Cart remove(UUID userId, UUID productId) {
        jdbc.sql("DELETE FROM cart_items WHERE user_id = ? AND product_id = ?").params(userId, productId).update();
        return get(userId);
    }

    /** Adds a guest cart to the saved one; unknown products are skipped and totals are capped at stock. */
    public Cart merge(UUID userId, List<MergeItem> items) {
        for (MergeItem item : items) {
            products.findById(item.productId()).filter(Product::isActive).ifPresent(product -> {
                int current = quantities(userId).getOrDefault(product.getId(), 0);
                int target = Math.min(current + Math.max(item.quantity(), 0), product.getStock());
                if (target > 0) {
                    upsert(userId, product.getId(), target);
                }
            });
        }
        return get(userId);
    }

    public void clear(UUID userId) {
        jdbc.sql("DELETE FROM cart_items WHERE user_id = ?").param(userId).update();
    }

    /** productId to quantity, in the order items were first added. */
    @Transactional(readOnly = true)
    public Map<UUID, Integer> quantities(UUID userId) {
        Map<UUID, Integer> result = new LinkedHashMap<>();
        jdbc.sql("SELECT product_id, quantity FROM cart_items WHERE user_id = ? ORDER BY created_at, product_id")
                .param(userId)
                .query(rs -> {
                    result.put(rs.getObject(1, UUID.class), rs.getInt(2));
                });
        return result;
    }

    private void upsert(UUID userId, UUID productId, int quantity) {
        jdbc.sql("""
                INSERT INTO cart_items (user_id, product_id, quantity) VALUES (?, ?, ?)
                ON CONFLICT (user_id, product_id) DO UPDATE SET quantity = EXCLUDED.quantity, updated_at = now()""")
                .params(userId, productId, quantity)
                .update();
    }

    private Product activeProduct(UUID productId) {
        return products.findById(productId).filter(Product::isActive)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Product"));
    }
}
