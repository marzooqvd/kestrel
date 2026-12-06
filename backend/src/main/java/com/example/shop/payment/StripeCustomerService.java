package com.example.shop.payment;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.shop.common.exception.AppException;
import com.example.shop.common.exception.ErrorCode;
import com.example.shop.user.User;
import com.example.shop.user.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class StripeCustomerService {
    private final UserRepository users;
    private final PaymentGateway gateway;

    /** The user's Stripe customer id, creating the customer on first use. */
    @Transactional
    public String ensureCustomerId(UUID userId) {
        User user = users.findById(userId).orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "User"));
        if (user.getStripeCustomerId() == null) {
            user.setStripeCustomerId(gateway.createCustomer(user.getId(), user.getEmail(),
                    user.getFirstName() + " " + user.getLastName()));
        }
        return user.getStripeCustomerId();
    }
}
