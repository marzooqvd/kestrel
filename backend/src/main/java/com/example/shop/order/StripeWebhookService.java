package com.example.shop.order;

import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.shop.common.config.AppProperties;
import com.example.shop.common.exception.AppException;
import com.example.shop.common.exception.ErrorCode;
import com.example.shop.payment.PaymentGateway;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.net.Webhook;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Verifies, de-duplicates and dispatches Stripe events. The payload is read as a JSON tree rather than through
 * Stripe's typed models so events keep parsing whatever API version the account sends them in.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StripeWebhookService {
    private final JdbcClient jdbc;
    private final JsonMapper jsonMapper;
    private final OrderService orderService;
    private final PaymentGateway gateway;
    private final AppProperties props;

    /** The event id is recorded in the same transaction as its effects, so a failed handler lets Stripe retry. */
    @Transactional
    public void handle(String payload, String signature) {
        verify(payload, signature);
        JsonNode event = jsonMapper.readTree(payload);
        String id = text(event, "/id");
        String type = text(event, "/type");
        int inserted = jdbc.sql("INSERT INTO stripe_events (id, type) VALUES (?, ?) ON CONFLICT (id) DO NOTHING")
                .params(id, type)
                .update();
        if (inserted == 0) {
            log.info("Stripe event {} ({}) already handled", id, type);
            return;
        }
        log.info("Stripe event {} ({})", id, type);
        JsonNode object = event.at("/data/object");
        switch (type) {
            case "checkout.session.completed" -> {
                if ("paid".equals(text(object, "/payment_status"))) {
                    orderService.completeCheckout(uuid(text(object, "/metadata/orderId")), text(object, "/id"),
                            text(object, "/payment_intent"), shipping(object));
                }
            }
            case "checkout.session.expired" -> orderService.expireCheckout(uuid(text(object, "/metadata/orderId")), text(object, "/id"));
            case "refund.updated" -> orderService.settleRefund(text(object, "/id"), uuid(text(object, "/metadata/refundId")),
                    text(object, "/status"));
            // Since API 2022-11-15 a charge no longer embeds its refunds, so ask Stripe for them.
            case "charge.refunded" -> gateway.listRefunds(text(object, "/id"))
                    .forEach(r -> orderService.settleRefund(r.id(), r.refundId(), r.status()));
            default -> log.debug("Ignoring Stripe event type {}", type);
        }
    }

    private void verify(String payload, String signature) {
        String secret = props.stripe().webhookSecret();
        if (secret == null || secret.isBlank()) {
            log.error("STRIPE_WEBHOOK_SECRET is not set; rejecting webhook");
            throw new AppException(ErrorCode.INVALID_WEBHOOK_SIGNATURE);
        }
        if (signature == null) {
            throw new AppException(ErrorCode.INVALID_WEBHOOK_SIGNATURE);
        }
        try {
            Webhook.Signature.verifyHeader(payload, signature, secret, Webhook.DEFAULT_TOLERANCE);
        } catch (SignatureVerificationException e) {
            throw new AppException(ErrorCode.INVALID_WEBHOOK_SIGNATURE);
        }
    }

    /** Newer API versions nest shipping under collected_information; older ones have it at the top. */
    private static Address shipping(JsonNode session) {
        for (String path : List.of("/collected_information/shipping_details", "/shipping_details", "/customer_details")) {
            JsonNode details = session.at(path);
            JsonNode a = details.at("/address");
            if (a.isObject()) {
                return new Address(text(details, "/name"), text(a, "/line1"), text(a, "/line2"), text(a, "/city"),
                        text(a, "/state"), text(a, "/postal_code"), text(a, "/country"));
            }
        }
        return null;
    }

    static String text(JsonNode node, String pointer) {
        JsonNode value = node.at(pointer);
        return value.isValueNode() && !value.isNull() ? value.asString() : null;
    }

    static UUID uuid(String value) {
        try {
            return value == null ? null : UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
