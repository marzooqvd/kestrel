package com.example.shop.cart;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.cart.CartService.Cart;
import com.example.shop.cart.CartService.MergeRequest;
import com.example.shop.cart.CartService.QuantityRequest;
import com.example.shop.catalog.CatalogDtos.ProductSummary;
import com.example.shop.common.security.CurrentUserId;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class CartController {
    private final CartService cartService;
    private final WishlistService wishlistService;

    @GetMapping("/cart")
    public Cart cart(@CurrentUserId UUID userId) {
        return cartService.get(userId);
    }

    @PutMapping("/cart/items/{productId}")
    public Cart setQuantity(@CurrentUserId UUID userId, @PathVariable UUID productId,
            @Valid @RequestBody QuantityRequest request) {
        return cartService.setQuantity(userId, productId, request.quantity());
    }

    @DeleteMapping("/cart/items/{productId}")
    public Cart remove(@CurrentUserId UUID userId, @PathVariable UUID productId) {
        return cartService.remove(userId, productId);
    }

    @PostMapping("/cart/merge")
    public Cart merge(@CurrentUserId UUID userId, @Valid @RequestBody MergeRequest request) {
        return cartService.merge(userId, request.items());
    }

    @GetMapping("/wishlist")
    public List<ProductSummary> wishlist(@CurrentUserId UUID userId) {
        return wishlistService.list(userId);
    }

    @PutMapping("/wishlist/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void addToWishlist(@CurrentUserId UUID userId, @PathVariable UUID productId) {
        wishlistService.add(userId, productId);
    }

    @DeleteMapping("/wishlist/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeFromWishlist(@CurrentUserId UUID userId, @PathVariable UUID productId) {
        wishlistService.remove(userId, productId);
    }
}
