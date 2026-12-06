package com.example.shop.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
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
        assertThat(sent.expiresAt()).isCloseTo(Instant.now().plus(Duration.ofMinutes(31)), within(5, ChronoUnit.SECONDS));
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
        assertThat(stock(kettle)).isEqualTo(3);
        assertThat(stock(cup)).isZero();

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
    void theLastUnitGoesToTheFirstCheckout() throws Exception {
        Product lastOne = newProduct(1_000, 1);
        Login rival = signUp(UserRole.CUSTOMER);
        addToCart(customer, lastOne, 1);
        addToCart(rival, lastOne, 1);

        checkout(customer);
        mvc.perform(rival.auth(post("/checkout"))).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(5001));
        assertThat(stock(lastOne)).isZero();
        mvc.perform(rival.auth(get("/orders"))).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void stripeFailureCancelsTheOrderAndReleasesItsStock() throws Exception {
        Product lamp = newProduct(1_000, 1);
        addToCart(customer, lamp, 1);
        stripe.failCheckout = true;
        try {
            mvc.perform(customer.auth(post("/checkout"))).andExpect(status().isBadGateway()).andExpect(jsonPath("$.code").value(6004));
        } finally {
            stripe.failCheckout = false;
        }
        mvc.perform(customer.auth(get("/orders"))).andExpect(jsonPath("$.content[0].status").value("CANCELLED"));
        assertThat(stock(lamp)).isEqualTo(1);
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

        stripeEvent(eventId, "checkout.session.completed", sessionObject(sessionId, orderId, "paid")).andExpect(status().isOk());

        mvc.perform(customer.auth(get("/orders/{id}", orderId)))
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.paidAt").isString())
                .andExpect(jsonPath("$.shippingAddress.city").value("Lahore"))
                .andExpect(jsonPath("$.shippingAddress.postalCode").value("54000"));
        assertThat(stock(kettle)).isEqualTo(3);
        assertThat(stock(cup)).isZero();
        mvc.perform(customer.auth(get("/cart"))).andExpect(jsonPath("$.items").isEmpty());

        // The same event again, a second delivery under a new id, and a late expiry all change nothing.
        stripeEvent(eventId, "checkout.session.completed", sessionObject(sessionId, orderId, "paid")).andExpect(status().isOk());
        stripeEvent("evt_" + UUID.randomUUID(), "checkout.session.completed", sessionObject(sessionId, orderId, "paid"))
                .andExpect(status().isOk());
        stripeEvent("evt_" + UUID.randomUUID(), "checkout.session.expired", sessionObject(sessionId, orderId, "unpaid"))
                .andExpect(status().isOk());
        assertThat(stock(kettle)).isEqualTo(3);
        mvc.perform(customer.auth(get("/orders/{id}", orderId))).andExpect(jsonPath("$.status").value("PAID"));
        assertThat(stripe.refundedInFull).doesNotContain("pi_" + orderId.toString().replace("-", ""));
    }

    @Test
    void aPaymentForACancelledOrderIsRefundedInFull() throws Exception {
        Product kettle = newProduct(2_000, 5);
        addToCart(customer, kettle, 1);
        UUID orderId = checkout(customer);
        String sessionId = "cs_test_" + UUID.randomUUID();
        stripeEvent("evt_" + UUID.randomUUID(), "checkout.session.expired", sessionObject(sessionId, orderId, "unpaid"))
                .andExpect(status().isOk());

        String paid = "evt_" + UUID.randomUUID();
        stripeEvent(paid, "checkout.session.completed", sessionObject(sessionId, orderId, "paid")).andExpect(status().isOk());
        stripeEvent(paid, "checkout.session.completed", sessionObject(sessionId, orderId, "paid")).andExpect(status().isOk());

        assertThat(stripe.refundedInFull).containsOnlyOnce("pi_" + orderId.toString().replace("-", ""));
        mvc.perform(customer.auth(get("/orders/{id}", orderId)))
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.paidAt").doesNotExist());
        assertThat(stock(kettle)).isEqualTo(5);
    }

    @Test
    void theShippingAddressComesOnlyFromCollectedInformation() throws Exception {
        addToCart(customer, newProduct(1_000, 5), 1);
        UUID orderId = checkout(customer);
        String billingAddressOnly = """
                {"id": "cs_test_%s", "object": "checkout.session", "payment_status": "paid", "payment_intent": "pi_%s",
                 "metadata": {"orderId": "%s"},
                 "shipping_details": {"name": "Old Shape", "address": {"line1": "2 Legacy Ln", "city": "Karachi",
                   "postal_code": "74000", "country": "PK"}},
                 "customer_details": {"name": "Card Holder", "address": {"line1": "9 Billing Rd", "city": "Islamabad",
                   "postal_code": "44000", "country": "PK"}}}"""
                .formatted(UUID.randomUUID(), UUID.randomUUID(), orderId);

        stripeEvent("evt_" + UUID.randomUUID(), "checkout.session.completed", billingAddressOnly).andExpect(status().isOk());

        mvc.perform(customer.auth(get("/orders/{id}", orderId)))
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.shippingAddress").doesNotExist());
    }

    @Test
    void unpaidCompletionWaitsAndExpiryCancels() throws Exception {
        Product kettle = newProduct(2_000, 5);
        addToCart(customer, kettle, 1);
        UUID orderId = checkout(customer);
        String sessionId = "cs_test_" + UUID.randomUUID();

        stripeEvent("evt_" + UUID.randomUUID(), "checkout.session.completed", sessionObject(sessionId, orderId, "unpaid"))
                .andExpect(status().isOk());
        mvc.perform(customer.auth(get("/orders/{id}", orderId))).andExpect(jsonPath("$.status").value("PENDING_PAYMENT"));
        assertThat(stock(kettle)).isEqualTo(4);

        stripeEvent("evt_" + UUID.randomUUID(), "checkout.session.expired", sessionObject(sessionId, orderId, "unpaid"))
                .andExpect(status().isOk());
        mvc.perform(customer.auth(get("/orders/{id}", orderId))).andExpect(jsonPath("$.status").value("CANCELLED"));
        assertThat(stock(kettle)).isEqualTo(5);
        mvc.perform(customer.auth(get("/cart"))).andExpect(jsonPath("$.itemCount").value(1));

        stripeEvent("evt_" + UUID.randomUUID(), "checkout.session.expired", sessionObject(sessionId, orderId, "unpaid"))
                .andExpect(status().isOk());
        assertThat(stock(kettle)).isEqualTo(5);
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
