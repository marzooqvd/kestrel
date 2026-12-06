package com.example.shop.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.example.shop.FakePaymentGateway.RefundAttempt;
import com.example.shop.FakePaymentGateway.RefundFailure;
import com.example.shop.IntegrationTest;
import com.example.shop.catalog.Product;
import com.example.shop.payment.PaymentGateway.RefundState;
import com.example.shop.user.UserRole;
import com.jayway.jsonpath.JsonPath;

class AdminOrderIntegrationTest extends IntegrationTest {
    @Autowired
    private RefundSender refundSender;

    private Login manager;
    private Login customer;

    @BeforeEach
    void setUp() throws Exception {
        manager = signUp(UserRole.MANAGER);
        customer = signUp(UserRole.CUSTOMER);
    }

    private ResultActions setStatus(UUID orderId, String status) throws Exception {
        return mvc.perform(manager.auth(patch("/admin/orders/{id}/status", orderId)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\": \"%s\"}".formatted(status)));
    }

    private ResultActions refund(UUID orderId, long amount) throws Exception {
        return refund(orderId, amount, false);
    }

    private ResultActions refund(UUID orderId, long amount, boolean restock) throws Exception {
        return mvc.perform(manager.auth(post("/admin/orders/{id}/refunds", orderId)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"amountCents\": %d, \"reason\": \"returned\", \"restock\": %s}".formatted(amount, restock)));
    }

    private void settle(UUID refundId, String stripeStatus) throws Exception {
        stripeEvent("evt_" + UUID.randomUUID(), "refund.updated",
                refundObject(stripe.refundFor(refundId).stripeRefundId(), refundId, stripeStatus)).andExpect(status().isOk());
    }

        private UUID refundId(ResultActions result) throws Exception {
        return UUID.fromString(JsonPath.read(json(result.andReturn()), "$.id"));
    }

    private static String refundObject(String stripeRefundId, UUID refundId, String status) {
        return """
                {"id": "%s", "object": "refund", "status": "%s", "metadata": {"refundId": "%s"}}"""
                .formatted(stripeRefundId, status, refundId);
    }

    private int stockOf(Product product) {
        return productRepository.findById(product.getId()).orElseThrow().getStock();
    }

    private ResultActions order(UUID orderId) throws Exception {
        return mvc.perform(manager.auth(get("/admin/orders/{id}", orderId)));
    }

    @Test
    void manualTransitionsFollowTheTable() throws Exception {
        UUID paid = paidOrder(customer, newProduct(1_000, 5));
        setStatus(paid, "CANCELLED").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(6002));
        setStatus(paid, "SHIPPED").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SHIPPED"));
        setStatus(paid, "PAID").andExpect(status().isConflict());
        setStatus(paid, "DELIVERED").andExpect(status().isOk());
        setStatus(paid, "SHIPPED").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(6002));

        Product held = newProduct(500, 5);
        addToCart(customer, held, 2);
        UUID pending = checkout(customer);
        assertThat(stockOf(held)).isEqualTo(3);
        setStatus(pending, "SHIPPED").andExpect(status().isConflict());
        setStatus(pending, "CANCELLED").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));
        assertThat(stripe.expiredSessions).hasSizeGreaterThan(0);
        assertThat(stockOf(held)).isEqualTo(5);
        setStatus(pending, "CANCELLED").andExpect(status().isConflict());
        assertThat(stockOf(held)).isEqualTo(5);
        mvc.perform(manager.auth(patch("/admin/orders/{id}/status", pending)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\": \"LOST\"}")).andExpect(status().isBadRequest());
    }

    @Test
    void cancellingAnOrderWhosePaymentAlreadyCompletedIsRejected() throws Exception {
        addToCart(customer, newProduct(500, 5), 1);
        UUID pending = checkout(customer);
        stripe.sessionsComplete = true;
        try {
            setStatus(pending, "CANCELLED").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(6002));
        } finally {
            stripe.sessionsComplete = false;
        }
        order(pending).andExpect(jsonPath("$.status").value("PENDING_PAYMENT"));
    }

    @Test
    void aRestockingRefundReturnsTheItemsOnceStripeConfirmsIt() throws Exception {
        Product pan = newProduct(2_000, 5);
        UUID orderId = paidOrder(customer, pan);
        assertThat(stockOf(pan)).isEqualTo(4);

        UUID first = refundId(refund(orderId, 1_000, true).andExpect(status().isCreated()));
        assertThat(stockOf(pan)).as("nothing returns before Stripe confirms").isEqualTo(4);
        order(orderId).andExpect(jsonPath("$.restocked").value(false));

        settle(first, "succeeded");
        assertThat(stockOf(pan)).isEqualTo(5);
        order(orderId).andExpect(jsonPath("$.restocked").value(true));

        settle(refundId(refund(orderId, 1_000, true).andExpect(status().isCreated())), "succeeded");
        assertThat(stockOf(pan)).as("an order returns its items once").isEqualTo(5);
    }

    @Test
    void aRefundWithoutRestockOrOneThatFailsLeavesStockAlone() throws Exception {
        Product pan = newProduct(2_000, 5);
        UUID orderId = paidOrder(customer, pan);

        settle(refundId(refund(orderId, 500, true).andExpect(status().isCreated())), "failed");
        settle(refundId(refund(orderId, 2_000, false).andExpect(status().isCreated())), "succeeded");

        assertThat(stockOf(pan)).isEqualTo(4);
        order(orderId).andExpect(jsonPath("$.status").value("REFUNDED")).andExpect(jsonPath("$.restocked").value(false));
    }

    @Test
    void refundsSettleThroughWebhooksToPartialThenFull() throws Exception {
        UUID orderId = paidOrder(customer, newProduct(2_000, 5), newProduct(3_000, 5));

        UUID first = refundId(refund(orderId, 2_000).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.amountCents").value(2_000)));
        assertThat(stripe.refundFor(first).paymentIntentId()).startsWith("pi_");
        assertThat(stripe.refundFor(first).amountCents()).isEqualTo(2_000);

        refund(orderId, 3_001).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(6003));

        String firstStripeId = stripe.refundFor(first).stripeRefundId();
        String settled = "evt_" + UUID.randomUUID();
        stripeEvent(settled, "refund.updated", refundObject(firstStripeId, first, "succeeded")).andExpect(status().isOk());
        stripeEvent(settled, "refund.updated", refundObject(firstStripeId, first, "succeeded")).andExpect(status().isOk());
        order(orderId).andExpect(jsonPath("$.status").value("PARTIALLY_REFUNDED"))
                .andExpect(jsonPath("$.refundedCents").value(2_000))
                .andExpect(jsonPath("$.refunds[0].status").value("SUCCEEDED"));

        UUID second = refundId(refund(orderId, 3_000).andExpect(status().isCreated()));
        String charge = "ch_" + UUID.randomUUID();
        stripe.refundsByCharge.put(charge, List.of(
                new RefundState(firstStripeId, "succeeded", first),
                new RefundState(stripe.refundFor(second).stripeRefundId(), "succeeded", second)));
        stripeEvent("evt_" + UUID.randomUUID(), "charge.refunded", "{\"id\": \"%s\", \"object\": \"charge\"}".formatted(charge))
                .andExpect(status().isOk());

        order(orderId).andExpect(jsonPath("$.status").value("REFUNDED"))
                .andExpect(jsonPath("$.refundedCents").value(5_000))
                .andExpect(jsonPath("$.refunds[*].status").value(contains("SUCCEEDED", "SUCCEEDED")));
        mvc.perform(customer.auth(get("/orders/{id}", orderId))).andExpect(jsonPath("$.refundedCents").value(5_000));
        refund(orderId, 1).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(6003));
    }

    @Test
    void failedRefundFreesTheAmountAgain() throws Exception {
        UUID orderId = paidOrder(customer, newProduct(4_000, 5));
        UUID refund = refundId(refund(orderId, 4_000).andExpect(status().isCreated()));
        refund(orderId, 1).andExpect(status().isConflict());

        stripeEvent("evt_" + UUID.randomUUID(), "refund.updated",
                refundObject(stripe.refundFor(refund).stripeRefundId(), refund, "failed")).andExpect(status().isOk());
        order(orderId).andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.refundedCents").value(0))
                .andExpect(jsonPath("$.refunds[0].status").value("FAILED"));

        stripe.refundFailure = RefundFailure.REJECTED;
        try {
            refund(orderId, 1_000).andExpect(status().isBadGateway()).andExpect(jsonPath("$.code").value(6004));
        } finally {
            stripe.refundFailure = null;
        }
        order(orderId).andExpect(jsonPath("$.refunds[1].status").value("FAILED"));
        refund(orderId, 4_000).andExpect(status().isCreated());
    }

    @Test
    void aRefundWithAnUnknownOutcomeStaysPendingAndIsRetriedUnderTheSameKey() throws Exception {
        UUID orderId = paidOrder(customer, newProduct(3_000, 5));
        String paymentIntent = "pi_" + orderId.toString().replace("-", "");
        UUID refund;
        stripe.refundFailure = RefundFailure.TIMEOUT_AFTER_STRIPE_REFUNDED;
        try {
            refund = refundId(refund(orderId, 3_000).andExpect(status().isCreated())
                    .andExpect(jsonPath("$.status").value("PENDING")));
            refund(orderId, 1).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(6003));
            refundSender.retryUnsent();
        } finally {
            stripe.refundFailure = null;
        }
        order(orderId).andExpect(jsonPath("$.refunds[0].status").value("PENDING"));

        refundSender.retryUnsent();
        refundSender.retryUnsent();

        assertThat(stripe.refundAttempts).filteredOn(a -> a.paymentIntentId().equals(paymentIntent))
                .extracting(RefundAttempt::refundId).containsExactly(refund, refund, refund);
        String stripeRefundId = stripe.refundFor(refund).stripeRefundId();
        stripeEvent("evt_" + UUID.randomUUID(), "refund.updated",
                "{\"id\": \"%s\", \"object\": \"refund\", \"status\": \"succeeded\", \"metadata\": {}}".formatted(stripeRefundId))
                .andExpect(status().isOk());
        order(orderId).andExpect(jsonPath("$.status").value("REFUNDED"))
                .andExpect(jsonPath("$.refundedCents").value(3_000))
                .andExpect(jsonPath("$.refunds[0].status").value("SUCCEEDED"));
    }

    @Test
    void aRetriedRefundThatStripeRejectsIsFailed() throws Exception {
        UUID orderId = paidOrder(customer, newProduct(2_500, 5));
        stripe.refundFailure = RefundFailure.TIMEOUT_AFTER_STRIPE_REFUNDED;
        try {
            refund(orderId, 2_500).andExpect(status().isCreated());
            stripe.refundFailure = RefundFailure.REJECTED;
            refundSender.retryUnsent();
        } finally {
            stripe.refundFailure = null;
        }
        order(orderId).andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.refunds[0].status").value("FAILED"));
        refund(orderId, 2_500).andExpect(status().isCreated());
    }

    @Test
    void orderDetailCarriesWhatIsRefundableAndWhereStaffMayMoveIt() throws Exception {
        UUID orderId = paidOrder(customer, newProduct(2_000, 5), newProduct(3_000, 5));
        addToCart(customer, newProduct(700, 5), 1);
        UUID pending = checkout(customer);
        order(pending).andExpect(jsonPath("$.refundableCents").value(0))
                .andExpect(jsonPath("$.allowedTransitions").value(contains("CANCELLED")));

        order(orderId).andExpect(jsonPath("$.refundableCents").value(5_000))
                .andExpect(jsonPath("$.allowedTransitions").value(contains("SHIPPED")));

        UUID first = refundId(refund(orderId, 1_500));
        order(orderId).andExpect(jsonPath("$.refundableCents").value(3_500));
        stripeEvent("evt_" + UUID.randomUUID(), "refund.updated",
                refundObject(stripe.refundFor(first).stripeRefundId(), first, "succeeded")).andExpect(status().isOk());
        refund(orderId, 1_000);
        mvc.perform(customer.auth(get("/orders/{id}", orderId))).andExpect(jsonPath("$.refundableCents").value(2_500));

        setStatus(orderId, "CANCELLED").andExpect(status().isConflict());
        order(orderId).andExpect(jsonPath("$.status").value("PARTIALLY_REFUNDED"))
                .andExpect(jsonPath("$.allowedTransitions").isEmpty());
    }

    @Test
    void unpaidOrdersCannotBeRefunded() throws Exception {
        addToCart(customer, newProduct(900, 5), 1);
        UUID pending = checkout(customer);
        refund(pending, 100).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(6003));
    }

    @Test
    void listFiltersByStatusEmailAndNumber() throws Exception {
        UUID paid = paidOrder(customer, newProduct(1_500, 5));
        Long number = ((Number) JsonPath.read(json(order(paid).andReturn()), "$.number")).longValue();

        mvc.perform(manager.auth(get("/admin/orders")).param("q", customer.email().toUpperCase()))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].customerEmail").value(customer.email()));
        mvc.perform(manager.auth(get("/admin/orders")).param("q", "#" + number))
                .andExpect(jsonPath("$.content[*].id").value(contains(paid.toString())));
        mvc.perform(manager.auth(get("/admin/orders")).param("status", "PAID").param("size", "100"))
                .andExpect(jsonPath("$.content[*].id").value(hasItem(paid.toString())));
        mvc.perform(manager.auth(get("/admin/orders")).param("status", "REFUNDED").param("q", customer.email()))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void statsCountPaidRevenueMinusRefunds() throws Exception {
        String before = json(mvc.perform(manager.auth(get("/admin/stats"))).andExpect(status().isOk()).andReturn());
        long revenueBefore = ((Number) JsonPath.read(before, "$.revenueCents")).longValue();
        long paidBefore = ((Number) JsonPath.read(before, "$.paidOrdersCount")).longValue();

        Product scarce = newProduct(10_000, 6);
        UUID orderId = paidOrder(customer, scarce);
        UUID refund = refundId(refund(orderId, 2_500));
        stripeEvent("evt_" + UUID.randomUUID(), "refund.updated",
                refundObject(stripe.refundFor(refund).stripeRefundId(), refund, "succeeded")).andExpect(status().isOk());

        String after = json(mvc.perform(manager.auth(get("/admin/stats")))
                .andExpect(jsonPath("$.revenueByDay.length()").value(30))
                .andExpect(jsonPath("$.recentOrders.length()").value(lessThanOrEqualTo(8)))
                .andExpect(jsonPath("$.recentOrders[0].id").value(orderId.toString()))
                .andExpect(jsonPath("$.lowStock[*].id").value(hasItem(scarce.getId().toString())))
                .andReturn());
        assertThat(((Number) JsonPath.read(after, "$.revenueCents")).longValue()).isEqualTo(revenueBefore + 7_500);
        assertThat(((Number) JsonPath.read(after, "$.paidOrdersCount")).longValue()).isEqualTo(paidBefore + 1);
        assertThat(((Number) JsonPath.read(after, "$.revenueByDay[29].revenueCents")).longValue()).isGreaterThanOrEqualTo(7_500);
        assertThat(((Number) JsonPath.read(after, "$.customersCount")).longValue()).isPositive();
    }
}
