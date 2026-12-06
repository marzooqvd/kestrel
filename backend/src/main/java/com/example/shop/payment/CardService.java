package com.example.shop.payment;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.example.shop.common.config.AppProperties;
import com.example.shop.common.exception.AppException;
import com.example.shop.common.exception.ErrorCode;
import com.example.shop.payment.PaymentGateway.SavedCard;
import com.example.shop.user.UserRepository;

import lombok.RequiredArgsConstructor;

/** Cards saved on the user's Stripe customer. Stripe holds the card data; we only keep the customer id. */
@Service
@RequiredArgsConstructor
public class CardService {
    private final UserRepository users;
    private final StripeCustomerService stripeCustomers;
    private final PaymentGateway gateway;
    private final AppProperties props;

    public record SetupIntentResponse(String clientSecret, String publishableKey) {
    }

    public List<SavedCard> list(UUID userId) {
        String customerId = customerId(userId);
        return customerId == null ? List.of() : gateway.listCards(customerId);
    }

    public SetupIntentResponse setupIntent(UUID userId) {
        return new SetupIntentResponse(gateway.createSetupIntent(stripeCustomers.ensureCustomerId(userId)),
                props.stripe().publishableKey());
    }

    public void detach(UUID userId, String paymentMethodId) {
        String customerId = customerId(userId);
        if (customerId == null || !gateway.detachCard(customerId, paymentMethodId)) {
            throw new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Card");
        }
    }

    private String customerId(UUID userId) {
        return users.findById(userId).orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "User"))
                .getStripeCustomerId();
    }
}
