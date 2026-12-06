package com.example.shop.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.example.shop.common.exception.AppException;
import com.example.shop.common.exception.ErrorCode;
import com.stripe.StripeClient;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

class StripePaymentGatewayTest {
    private record Reply(int status, String json) {
    }

    private record Received(String method, String path, String idempotencyKey, String body) {
    }

    private final Map<String, Reply> replies = new ConcurrentHashMap<>();
    private final List<Received> received = new CopyOnWriteArrayList<>();
    private HttpServer stripe;
    private StripePaymentGateway gateway;

    @BeforeEach
    void startFakeStripe() throws IOException {
        stripe = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        stripe.createContext("/", this::answer);
        stripe.start();
        gateway = new StripePaymentGateway(StripeClient.builder().setApiKey("sk_test_fake")
                .setApiBase("http://localhost:" + stripe.getAddress().getPort()).build());
    }

    @AfterEach
    void stopFakeStripe() {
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
