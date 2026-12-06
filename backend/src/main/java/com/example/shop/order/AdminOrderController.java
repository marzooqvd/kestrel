package com.example.shop.order;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.common.security.CurrentUserId;
import com.example.shop.common.web.PageResponse;
import com.example.shop.order.OrderDtos.OrderDetail;
import com.example.shop.order.OrderDtos.OrderSummary;
import com.example.shop.order.OrderDtos.RefundResponse;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/admin/orders")
@RequiredArgsConstructor
public class AdminOrderController {
    private final AdminOrderService adminOrderService;

    public record StatusRequest(@NotNull OrderStatus status) {
    }

    public record RefundRequest(@NotNull @Positive Long amountCents, @Size(max = 500) String reason, @NotNull Boolean restock) {
    }

    @GetMapping
    public PageResponse<OrderSummary> orders(@RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) String q, @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return adminOrderService.list(status, q, page, size);
    }

    @GetMapping("/{id}")
    public OrderDetail order(@PathVariable UUID id) {
        return adminOrderService.get(id);
    }

    @PatchMapping("/{id}/status")
    public OrderDetail changeStatus(@PathVariable UUID id, @Valid @RequestBody StatusRequest request) {
        return adminOrderService.changeStatus(id, request.status());
    }

    @PostMapping("/{id}/refunds")
    @ResponseStatus(HttpStatus.CREATED)
    public RefundResponse refund(@CurrentUserId UUID adminId, @PathVariable UUID id, @Valid @RequestBody RefundRequest request) {
        return adminOrderService.refund(id, request.amountCents(), request.reason(), request.restock(), adminId);
    }
}
