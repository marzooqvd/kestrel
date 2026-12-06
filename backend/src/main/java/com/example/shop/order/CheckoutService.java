package com.example.shop.order;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.shop.cart.CartService;
import com.example.shop.catalog.Product;
import com.example.shop.catalog.ProductRepository;
import com.example.shop.common.config.AppProperties;
import com.example.shop.common.exception.AppException;
import com.example.shop.common.exception.ErrorCode;
import com.example.shop.order.OrderDtos.CheckoutResponse;
import com.example.shop.payment.PaymentGateway;
import com.example.shop.payment.PaymentGateway.CheckoutLine;
import com.example.shop.payment.PaymentGateway.CheckoutRequest;
import com.example.shop.payment.StripeCustomerService;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CheckoutService {
    private static final Duration PAYMENT_WINDOW = Duration.ofMinutes(31);

    private final CartService cartService;
    private final ProductRepository products;
    private final OrderRepository orders;
    private final EntityManager entityManager;
    private final StripeCustomerService stripeCustomers;
    private final PaymentGateway gateway;
    private final TransactionTemplate tx;
    private final AppProperties props;
    private final StockReservations reservations;

    public CheckoutResponse checkout(UUID userId) {
        Order order = tx.execute(status -> placeOrder(userId));
        try {
            String customerId = stripeCustomers.ensureCustomerId(userId);
            List<CheckoutLine> lines = order.getItems().stream()
                    .map(i -> new CheckoutLine(i.getProductName(), i.getImageUrl(), i.getUnitPriceCents(), i.getQuantity()))
                    .toList();
            var session = gateway.createCheckoutSession(new CheckoutRequest(order.getId(), customerId, order.getCurrency(),
                    lines, props.websiteUrl() + "/checkout/success?order=" + order.getId(), props.websiteUrl() + "/cart",
                    Instant.now().plus(PAYMENT_WINDOW)));
            tx.executeWithoutResult(status -> orders.findById(order.getId()).orElseThrow().attachCheckoutSession(session.id()));
            return new CheckoutResponse(order.getId(), session.url());
        } catch (RuntimeException e) {
            tx.executeWithoutResult(status -> orders.lockById(order.getId()).ifPresent(reservations::cancelUnpaid));
            throw e;
        }
    }

    private Order placeOrder(UUID userId) {
        Map<UUID, Integer> quantities = cartService.quantities(userId);
        List<Product> lines = products.findAllById(quantities.keySet()).stream().filter(Product::isActive).toList();
        if (lines.isEmpty()) {
            throw new AppException(ErrorCode.CART_EMPTY);
        }
        List<OrderItem> items = lines.stream()
                .map(p -> new OrderItem(p.getId(), p.getName(), p.firstImage(), p.getPriceCents(), quantities.get(p.getId())))
                .toList();
        Order order = Order.place(entityManager.getReference(Customer.class, userId), props.storeCurrency(), items);
        reservations.reserve(order);
        return orders.save(order);
    }
}
