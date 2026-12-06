package com.example.shop.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import com.example.shop.IntegrationTest;
import com.example.shop.catalog.Product;
import com.example.shop.payment.PaymentGateway.CheckoutRequest;
import com.example.shop.user.UserRole;
import com.jayway.jsonpath.JsonPath;

class CheckoutWebhookIntegrationTest extends IntegrationTest {
    private Login customer;

    @BeforeEach
    void setUp() throws Exception {
        customer = signUp(UserRole.CUSTOMER);
    }

    private void addToCart(Login login, Product product, int quantity) throws Exception {
        mvc.perform(login.auth(put("/cart/items/{id}", product.getId())).contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantity\": %d}".formatted(quantity))).andExpect(status().isOk());
    }

    private UUID checkout(Login login) throws Exception {
        String body = json(mvc.perform(login.auth(post("/checkout"))).andExpect(status().isOk()).andReturn());
        assertThat((String) JsonPath.read(body, "$.checkoutUrl")).startsWith("https://checkout.stripe.com/");
        return UUID.fromString(JsonPath.read(body, "$.orderId"));
    }

    private static String session(String sessionId, UUID orderId, String paymentStatus) {
        return """
                {"id": "%s", "object": "checkout.session", "payment_status": "%s", "payment_intent": "pi_%s",
                 "metadata": {"orderId": "%s"},
                 "collected_information": {"shipping_details": {"name": "Sara Ali",
                   "address": {"line1": "1 Main St", "line2": null, "city": "Lahore", "state": "PB",
                               "postal_code": "54000", "country": "PK"}}}}"""
                .formatted(sessionId, paymentStatus, orderId.toString().substring(0, 8), orderId);
    }

    private int stock(Product product) {
        return productRepository.findById(product.getId()).orElseThrow().getStock();
    }

    @Test
    void checkoutCreatesAPendingOrderAndAStripeSession() throws Exception {
        Product kettle = newProduct(2_000, 5);
        Product cup = newProduct(500, 2);
        addToCart(customer, kettle, 2);
        addToCart(customer, cup, 2);

        UUID orderId = checkout(customer);

        CheckoutRequest sent = stripe.checkoutFor(orderId);
        assertThat(sent.customerId()).startsWith("cus_");
        assertThat(sent.currency()).isEqualTo("usd");
        assertThat(sent.successUrl()).isEqualTo("http://localhost:5173/checkout/success?order=" + orderId);
        assertThat(sent.cancelUrl()).isEqualTo("http://localhost:5173/cart");
        assertThat(sent.lines()).extracting(l -> l.unitAmountCents() * l.quantity()).containsExactlyInAnyOrder(4_000L, 1_000L);

        mvc.perform(customer.auth(get("/orders/{id}", orderId)))
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.totalCents").value(5_000))
                .andExpect(jsonPath("$.subtotalCents").value(5_000))
                .andExpect(jsonPath("$.itemCount").value(4))
                .andExpect(jsonPath("$.number").isNumber())
                .andExpect(jsonPath("$.customer.email").value(customer.email()))
                .andExpect(jsonPath("$.paidAt").doesNotExist());
        mvc.perform(customer.auth(get("/orders"))).andExpect(jsonPath("$.content[0].id").value(orderId.toString()));
        assertThat(stock(kettle)).isEqualTo(5);

        Login stranger = signUp(UserRole.CUSTOMER);
        mvc.perform(stranger.auth(get("/orders/{id}", orderId))).andExpect(status().isNotFound());
    }

    @Test
    void checkoutRejectsAnEmptyCartOrMissingStock() throws Exception {
        mvc.perform(customer.auth(post("/checkout"))).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(6001));

        Product lamp = newProduct(3_000, 3);
        addToCart(customer, lamp, 3);
        lamp.setStock(1);
        productRepository.save(lamp);
        mvc.perform(customer.auth(post("/checkout"))).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(5001));
    }

    @Test
    void stripeFailureCancelsTheOrder() throws Exception {
        addToCart(customer, newProduct(1_000, 1), 1);
        stripe.failCheckout = true;
        try {
            mvc.perform(customer.auth(post("/checkout"))).andExpect(status().isBadGateway()).andExpect(jsonPath("$.code").value(6004));
        } finally {
            stripe.failCheckout = false;
        }
        mvc.perform(customer.auth(get("/orders"))).andExpect(jsonPath("$.content[0].status").value("CANCELLED"));
    }

    @Test
    void paidWebhookSettlesTheOrderOnceEvenWhenReplayed() throws Exception {
        Product kettle = newProduct(2_000, 5);
        Product cup = newProduct(500, 2);
        addToCart(customer, kettle, 2);
        addToCart(customer, cup, 2);
        UUID orderId = checkout(customer);
        String sessionId = "cs_test_" + UUID.randomUUID();
        String eventId = "evt_" + UUID.randomUUID();

        stripeEvent(eventId, "checkout.session.completed", session(sessionId, orderId, "paid")).andExpect(status().isOk());

        mvc.perform(customer.auth(get("/orders/{id}", orderId)))
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.paidAt").isString())
                .andExpect(jsonPath("$.shippingAddress.city").value("Lahore"))
                .andExpect(jsonPath("$.shippingAddress.postalCode").value("54000"));
        assertThat(stock(kettle)).isEqualTo(3);
        assertThat(stock(cup)).isZero();
        mvc.perform(customer.auth(get("/cart"))).andExpect(jsonPath("$.items").isEmpty());

        // The same event again, a second delivery under a new id, and a late expiry all change nothing.
        stripeEvent(eventId, "checkout.session.completed", session(sessionId, orderId, "paid")).andExpect(status().isOk());
        stripeEvent("evt_" + UUID.randomUUID(), "checkout.session.completed", session(sessionId, orderId, "paid"))
                .andExpect(status().isOk());
        stripeEvent("evt_" + UUID.randomUUID(), "checkout.session.expired", session(sessionId, orderId, "unpaid"))
                .andExpect(status().isOk());
        assertThat(stock(kettle)).isEqualTo(3);
        mvc.perform(customer.auth(get("/orders/{id}", orderId))).andExpect(jsonPath("$.status").value("PAID"));
    }

    @Test
    void unpaidCompletionWaitsAndExpiryCancels() throws Exception {
        Product kettle = newProduct(2_000, 5);
        addToCart(customer, kettle, 1);
        UUID orderId = checkout(customer);
        String sessionId = "cs_test_" + UUID.randomUUID();

        stripeEvent("evt_" + UUID.randomUUID(), "checkout.session.completed", session(sessionId, orderId, "unpaid"))
                .andExpect(status().isOk());
        mvc.perform(customer.auth(get("/orders/{id}", orderId))).andExpect(jsonPath("$.status").value("PENDING_PAYMENT"));

        stripeEvent("evt_" + UUID.randomUUID(), "checkout.session.expired", session(sessionId, orderId, "unpaid"))
                .andExpect(status().isOk());
        mvc.perform(customer.auth(get("/orders/{id}", orderId))).andExpect(jsonPath("$.status").value("CANCELLED"));
        assertThat(stock(kettle)).isEqualTo(5);
        mvc.perform(customer.auth(get("/cart"))).andExpect(jsonPath("$.itemCount").value(1));
    }

    @Test
    void badSignaturesAreRejectedAndUnknownOrdersAreAcknowledged() throws Exception {
        String payload = "{\"id\": \"evt_x\", \"type\": \"checkout.session.completed\", \"data\": {\"object\": {}}}";
        mvc.perform(post("/webhooks/stripe").contentType(MediaType.APPLICATION_JSON).content(payload)
                .header("Stripe-Signature", "t=1,v1=deadbeef"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(6005));
        mvc.perform(post("/webhooks/stripe").contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isBadRequest());

        stripeEvent("evt_" + UUID.randomUUID(), "checkout.session.completed",
                "{\"id\": \"cs_test_unknown\", \"payment_status\": \"paid\", \"metadata\": {}}")
                .andExpect(status().isOk());
        stripeEvent("evt_" + UUID.randomUUID(), "customer.created", "{\"id\": \"cus_1\"}").andExpect(status().isOk());
    }
}
