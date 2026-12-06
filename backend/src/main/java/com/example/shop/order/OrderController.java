package com.example.shop.order;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.common.security.CurrentUserId;
import com.example.shop.common.web.PageResponse;
import com.example.shop.order.OrderDtos.CheckoutResponse;
import com.example.shop.order.OrderDtos.OrderDetail;
import com.example.shop.order.OrderDtos.OrderSummary;

import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class OrderController {
    private final CheckoutService checkoutService;
    private final OrderService orderService;
    private final StripeWebhookService webhookService;

    @PostMapping("/checkout")
    public CheckoutResponse checkout(@CurrentUserId UUID userId) {
        return checkoutService.checkout(userId);
    }

    @GetMapping("/orders")
    public PageResponse<OrderSummary> orders(@CurrentUserId UUID userId, @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return orderService.list(userId, page, size);
    }

    @GetMapping("/orders/{id}")
    public OrderDetail order(@CurrentUserId UUID userId, @PathVariable UUID id) {
        return orderService.get(userId, id);
    }

    @PostMapping("/webhooks/stripe")
    public void stripeWebhook(@RequestBody String payload,
            @RequestHeader(name = "Stripe-Signature", required = false) String signature) {
        webhookService.handle(payload, signature);
    }
}
