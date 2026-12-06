package com.example.shop.privacy;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.shop.auth.RefreshTokenRepository;
import com.example.shop.cart.CartService;
import com.example.shop.cart.CartService.Cart;
import com.example.shop.cart.WishlistService;
import com.example.shop.catalog.CatalogDtos.ProductSummary;
import com.example.shop.common.config.AppProperties;
import com.example.shop.order.OrderDtos.OrderDetail;
import com.example.shop.order.OrderService;
import com.example.shop.payment.PaymentGateway;
import com.example.shop.storage.StorageService;
import com.example.shop.user.User;
import com.example.shop.user.UserRepository;
import com.example.shop.user.UserResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataRequestProcessor {
    private final DataRequestRepository requests;
    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final OrderService orderService;
    private final WishlistService wishlistService;
    private final CartService cartService;
    private final PaymentGateway gateway;
    private final StorageService storage;
    private final JsonMapper jsonMapper;
    private final TransactionTemplate tx;
    private final AppProperties props;
    private final JdbcClient jdbc;

    record Export(Instant exportedAt, UserResponse profile, List<OrderDetail> orders, List<ProductSummary> wishlist, Cart cart) {
    }

    @Async
    public void process(UUID requestId) {
        DataRequest request = tx.execute(s -> {
            DataRequest r = requests.findById(requestId).orElseThrow();
            r.start();
            return r;
        });
        try {
            String resultKey = switch (request.getType()) {
                case EXPORT -> export(request);
                case DELETE -> {
                    erase(request.getUserId());
                    yield null;
                }
            };
            tx.executeWithoutResult(s -> requests.findById(requestId).orElseThrow().complete(resultKey));
            log.info("Data request {} ({}) completed", requestId, request.getType());
        } catch (RuntimeException e) {
            log.error("Data request {} ({}) failed", requestId, request.getType(), e);
            tx.executeWithoutResult(s -> requests.findById(requestId).orElseThrow().fail(e.getMessage()));
        }
    }

    private String export(DataRequest request) {
        UUID userId = request.getUserId();
        Export export = tx.execute(s -> new Export(Instant.now(),
                UserResponse.of(users.findById(userId).orElseThrow(), props.s3()),
                orderService.allDetails(userId), wishlistService.list(userId), cartService.get(userId)));
        String key = "exports/" + userId + "/" + request.getId() + ".json";
        storage.put(key, jsonMapper.writeValueAsBytes(export), "application/json");
        return key;
    }

    /** Orders stay for accounting, still pointing at the now anonymized user, but lose their shipping addresses. */
    private void erase(UUID userId) {
        String customerId = users.findById(userId).orElseThrow().getStripeCustomerId();
        if (customerId != null) {
            gateway.listCards(customerId).forEach(card -> gateway.detachCard(customerId, card.id()));
        }
        String avatarKey = tx.execute(s -> {
            User user = users.findById(userId).orElseThrow();
            String key = user.getAvatarKey();
            user.setFirstName("Deleted");
            user.setLastName("User");
            user.setEmail("deleted-" + userId + "@deleted.invalid");
            user.setAvatarKey(null);
            user.setPasswordHash(null);
            user.setActive(false);
            // Flush before the soft delete: Hibernate drops pending updates of an entity it is told to remove.
            users.saveAndFlush(user);
            users.delete(user);
            refreshTokens.revokeAllForUser(userId, Instant.now());
            jdbc.sql("UPDATE orders SET shipping_address = NULL, updated_at = now() WHERE user_id = ?").param(userId).update();
            return key;
        });
        storage.deleteQuietly(avatarKey);
        requests.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .filter(r -> r.getType() == DataRequest.Type.EXPORT && r.getResultKey() != null)
                .forEach(r -> storage.deleteQuietly(r.getResultKey()));
    }
}
