package com.example.shop.order;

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
    private final CartService cartService;
    private final ProductRepository products;
    private final OrderRepository orders;
    private final EntityManager entityManager;
    private final StripeCustomerService stripeCustomers;
    private final PaymentGateway gateway;
    private final TransactionTemplate tx;
    private final AppProperties props;

    /** Stripe is called between two short transactions, never while holding database locks. */
    public CheckoutResponse checkout(UUID userId) {
        Order order = tx.execute(status -> placeOrder(userId));
        try {
            String customerId = stripeCustomers.ensureCustomerId(userId);
            List<CheckoutLine> lines = order.getItems().stream()
                    .map(i -> new CheckoutLine(i.getProductName(), i.getImageUrl(), i.getUnitPriceCents(), i.getQuantity()))
                    .toList();
            var session = gateway.createCheckoutSession(new CheckoutRequest(order.getId(), customerId, order.getCurrency(),
                    lines, props.websiteUrl() + "/checkout/success?order=" + order.getId(), props.websiteUrl() + "/cart"));
            tx.executeWithoutResult(status -> orders.findById(order.getId()).orElseThrow().attachCheckoutSession(session.id()));
            return new CheckoutResponse(order.getId(), session.url());
        } catch (RuntimeException e) {
            tx.executeWithoutResult(status -> orders.findById(order.getId()).ifPresent(Order::cancelUnpaid));
            throw e;
        }
    }

    private Order placeOrder(UUID userId) {
        Map<UUID, Integer> quantities = cartService.quantities(userId);
        List<Product> lines = products.findAllById(quantities.keySet()).stream().filter(Product::isActive).toList();
        if (lines.isEmpty()) {
            throw new AppException(ErrorCode.CART_EMPTY);
        }
        for (Product product : lines) {
            if (quantities.get(product.getId()) > product.getStock()) {
                throw new AppException(ErrorCode.INSUFFICIENT_STOCK, product.getStock(), product.getName());
            }
        }
        List<OrderItem> items = lines.stream()
                .map(p -> new OrderItem(p.getId(), p.getName(), p.firstImage(), p.getPriceCents(), quantities.get(p.getId())))
                .toList();
        Customer customer = entityManager.getReference(Customer.class, userId);
        return orders.save(Order.place(customer, lines.getFirst().getCurrency(), items));
    }
}
