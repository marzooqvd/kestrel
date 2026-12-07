package com.example.shop.common.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {
    INTERNAL_ERROR(1000, HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong"),
    VALIDATION_FAILED(1001, HttpStatus.BAD_REQUEST, "Request validation failed"),
    RESOURCE_NOT_FOUND(1002, HttpStatus.NOT_FOUND, "%s not found"),
    INVALID_REQUEST(1003, HttpStatus.BAD_REQUEST, "Invalid request"),
    ROUTE_NOT_FOUND(1004, HttpStatus.NOT_FOUND, "Route not found"),
    METHOD_NOT_ALLOWED(1005, HttpStatus.METHOD_NOT_ALLOWED, "Method not allowed"),
    INVALID_FILE(1006, HttpStatus.BAD_REQUEST, "%s"),
    TOO_MANY_REQUESTS(1007, HttpStatus.TOO_MANY_REQUESTS, "Too many requests"),

    INVALID_CREDENTIALS(2001, HttpStatus.UNAUTHORIZED, "Invalid email or password"),
    UNAUTHENTICATED(2002, HttpStatus.UNAUTHORIZED, "Authentication required"),
    FORBIDDEN(2003, HttpStatus.FORBIDDEN, "You do not have access to this resource"),
    INVALID_REFRESH_TOKEN(2004, HttpStatus.UNAUTHORIZED, "Session expired, please sign in again"),
    ACCOUNT_DISABLED(2005, HttpStatus.FORBIDDEN, "This account is disabled"),

    EMAIL_ALREADY_REGISTERED(3001, HttpStatus.CONFLICT, "Email is already registered"),
    WRONG_PASSWORD(3002, HttpStatus.BAD_REQUEST, "Current password is incorrect"),
    CANNOT_MODIFY_SELF(3003, HttpStatus.CONFLICT, "You can't demote or deactivate your own account"),

    SLUG_TAKEN(4001, HttpStatus.CONFLICT, "Slug '%s' is already in use"),
    INVALID_CATEGORY(4002, HttpStatus.BAD_REQUEST, "Category %s does not exist"),
    INVALID_PARENT_CATEGORY(4003, HttpStatus.BAD_REQUEST, "A parent must be a top-level category"),
    CATEGORY_NOT_EMPTY(4004, HttpStatus.CONFLICT, "Category still has products or subcategories"),
    INVALID_LAYOUT(4005, HttpStatus.BAD_REQUEST, "Invalid layout: %s"),
    CURRENCY_NOT_SUPPORTED(4006, HttpStatus.BAD_REQUEST, "Prices must be in the store currency, %s"),
    STOCK_BELOW_ZERO(4008, HttpStatus.CONFLICT, "This change would take stock below zero"),

    INSUFFICIENT_STOCK(5001, HttpStatus.CONFLICT, "Only %d of %s left in stock"),

    CART_EMPTY(6001, HttpStatus.CONFLICT, "Your cart is empty"),
    INVALID_STATUS_TRANSITION(6002, HttpStatus.CONFLICT, "Can't move an order from %s to %s"),
    REFUND_NOT_ALLOWED(6003, HttpStatus.CONFLICT, "%s"),
    PAYMENT_PROVIDER_ERROR(6004, HttpStatus.BAD_GATEWAY, "Payment provider error, please try again"),
    INVALID_WEBHOOK_SIGNATURE(6005, HttpStatus.BAD_REQUEST, "Invalid webhook signature");

    private final int code;
    private final HttpStatus status;
    private final String messageTemplate;
}
