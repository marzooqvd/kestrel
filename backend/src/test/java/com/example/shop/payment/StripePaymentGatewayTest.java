package com.example.shop.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.example.shop.common.config.AppProperties;
import com.example.shop.common.exception.AppException;
import com.example.shop.common.exception.ErrorCode;
import com.example.shop.payment.PaymentGateway.CheckoutLine;
import com.example.shop.payment.PaymentGateway.CheckoutRequest;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

class StripePaymentGatewayTest {
    private static final UUID REFUND_ID = UUID.fromString("0190f0a8-0000-7000-8000-000000000001");

    private record Reply(int status, String json) {
    }

    private record Received(String method, String path, String idempotencyKey, String body) {
    }

    private final Map<String, Reply> replies = new ConcurrentHashMap<>();
    private final List<Received> received = new CopyOnWriteArrayList<>();
    private final CountDownLatch testEnded = new CountDownLatch(1);
    private HttpServer stripe;
    private StripePaymentGateway gateway;

    @BeforeEach
    void startFakeStripe() throws IOException {
        stripe = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        stripe.createContext("/", this::answer);
        stripe.start();
        gateway = gateway(fakeStripeBase(), Duration.ofSeconds(5));
    }

    @AfterEach
    void stopFakeStripe() {
        testEnded.countDown();
        stripe.stop(0);
    }

    private void answer(HttpExchange exchange) throws IOException {
        String key = exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath();
        received.add(new Received(exchange.getRequestMethod(), exchange.getRequestURI().getPath(),
                exchange.getRequestHeaders().getFirst("Idempotency-Key"),
                new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
        Reply reply = replies.getOrDefault(key, new Reply(500, error("api_error", null)));
        byte[] body = reply.json().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(reply.status(), body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }

    private static String error(String type, String code) {
        return """
                {"error": {"type": "%s", "code": %s, "message": "test"}}""".formatted(type, code == null ? "null" : "\"" + code + "\"");
    }

    private String fakeStripeBase() {
        return "http://localhost:" + stripe.getAddress().getPort();
    }

    private static StripePaymentGateway gateway(String apiBase, Duration readTimeout) {
        return new StripePaymentGateway(new AppProperties.Stripe("sk_test_fake", "pk_test_fake", "whsec_fake",
                URI.create(apiBase), Duration.ofSeconds(1), readTimeout));
    }

    @Test
    void callsGoToTheConfiguredApiBase() {
        replies.put("POST /v1/customers", new Reply(200, "{\"id\": \"cus_1\", \"object\": \"customer\"}"));

        assertThat(gateway.createCustomer(REFUND_ID, "sara@example.com", "Sara Ali")).isEqualTo("cus_1");
        assertThat(received).extracting(Received::path).containsExactly("/v1/customers");
    }

    @Test
    void aRefundIsCreatedUnderAKeyDerivedFromOurRefundId() {
        replies.put("POST /v1/refunds", new Reply(200, "{\"id\": \"re_1\", \"object\": \"refund\", \"status\": \"pending\"}"));

        assertThat(gateway.createRefund("pi_1", 2_500, REFUND_ID)).isEqualTo("re_1");
        Received request = received.getFirst();
        assertThat(request.idempotencyKey()).isEqualTo("refund-" + REFUND_ID);
        assertThat(request.body()).contains("payment_intent=pi_1", "amount=2500", "metadata[refundId]=" + REFUND_ID);
    }

    @Test
    void aRefundStripeAnswersWithAClientErrorIsRejected() {
        replies.put("POST /v1/refunds", new Reply(400, error("invalid_request_error", "charge_already_refunded")));

        assertThatThrownBy(() -> gateway.createRefund("pi_1", 2_500, REFUND_ID))
                .isInstanceOf(AppException.class).isNotInstanceOf(PaymentOutcomeUnknownException.class);
    }

    @Test
    void aRefundWhoseAnswerStallsPastTheReadTimeoutHasAnUnknownOutcome() {
        stripe.removeContext("/");
        stripe.createContext("/", exchange -> {
            try {
                testEnded.await(10, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            exchange.close();
        });
        StripePaymentGateway impatient = gateway(fakeStripeBase(), Duration.ofMillis(200));

        assertTimeoutPreemptively(Duration.ofSeconds(3), () -> assertThatThrownBy(
                () -> impatient.createRefund("pi_1", 2_500, REFUND_ID)).isInstanceOf(PaymentOutcomeUnknownException.class));
        assertThatThrownBy(() -> gateway("http://localhost:1", Duration.ofMillis(200)).createRefund("pi_1", 2_500, REFUND_ID))
                .isInstanceOf(PaymentOutcomeUnknownException.class);
    }

    @Test
    void aStripeServerErrorOrAConcurrentRetryHasAnUnknownOutcome() {
        replies.put("POST /v1/refunds", new Reply(500, error("api_error", null)));
        assertThatThrownBy(() -> gateway.createRefund("pi_1", 2_500, REFUND_ID)).isInstanceOf(PaymentOutcomeUnknownException.class);

        replies.put("POST /v1/refunds", new Reply(409, error("idempotency_error", null)));
        assertThatThrownBy(() -> gateway.createRefund("pi_1", 2_500, REFUND_ID)).isInstanceOf(PaymentOutcomeUnknownException.class);
    }

    @Test
    void aFullRefundOfAPaymentIsKeyedByThePaymentIntent() {
        replies.put("POST /v1/refunds", new Reply(200, "{\"id\": \"re_2\", \"object\": \"refund\", \"status\": \"pending\"}"));

        gateway.refundInFull("pi_7");

        Received request = received.getFirst();
        assertThat(request.idempotencyKey()).isEqualTo("refund-in-full-pi_7");
        assertThat(request.body()).contains("payment_intent=pi_7").doesNotContain("amount=");
    }

    @Test
    void aCheckoutSessionCarriesItsExpiry() {
        replies.put("POST /v1/checkout/sessions",
                new Reply(200, "{\"id\": \"cs_1\", \"object\": \"checkout.session\", \"url\": \"https://checkout.stripe.com/c/pay/cs_1\"}"));
        Instant expiresAt = Instant.parse("2026-12-07T12:31:00Z");

        gateway.createCheckoutSession(new CheckoutRequest(REFUND_ID, "cus_1", "usd",
                List.of(new CheckoutLine("Kettle", null, 2_000, 1)), "https://shop.test/ok", "https://shop.test/cart", expiresAt));

        assertThat(received.getFirst().body()).contains("expires_at=" + expiresAt.getEpochSecond());
    }

    @Test
    void detachingAMissingCardReportsItMissing() {
        replies.put("GET /v1/payment_methods/pm_gone", new Reply(404, error("invalid_request_error", "resource_missing")));

        assertThat(gateway.detachCard("cus_1", "pm_gone")).isFalse();
    }

    @Test
    void detachingAnotherCustomersCardReportsItMissing() {
        replies.put("GET /v1/payment_methods/pm_theirs",
                new Reply(200, "{\"id\": \"pm_theirs\", \"object\": \"payment_method\", \"customer\": \"cus_2\"}"));

        assertThat(gateway.detachCard("cus_1", "pm_theirs")).isFalse();
        assertThat(received).extracting(Received::method).containsExactly("GET");
    }

    @Test
    void anyOtherStripeErrorWhileDetachingPropagates() {
        replies.put("GET /v1/payment_methods/pm_1", new Reply(400, error("invalid_request_error", "parameter_invalid_empty")));

        assertThatThrownBy(() -> gateway.detachCard("cus_1", "pm_1"))
                .isInstanceOfSatisfying(AppException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PAYMENT_PROVIDER_ERROR));
    }
}
