package com.example.shop.common.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {
    // 1000–1999 general
    INTERNAL_ERROR(1000, HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong"),
    VALIDATION_FAILED(1001, HttpStatus.BAD_REQUEST, "Request validation failed"),
    RESOURCE_NOT_FOUND(1002, HttpStatus.NOT_FOUND, "%s not found"),
    INVALID_REQUEST(1003, HttpStatus.BAD_REQUEST, "Invalid request"),
    ROUTE_NOT_FOUND(1004, HttpStatus.NOT_FOUND, "Route not found"),
    METHOD_NOT_ALLOWED(1005, HttpStatus.METHOD_NOT_ALLOWED, "Method not allowed"),

    // 2000–2999 auth
    INVALID_CREDENTIALS(2001, HttpStatus.UNAUTHORIZED, "Invalid email or password"),
    UNAUTHENTICATED(2002, HttpStatus.UNAUTHORIZED, "Authentication required"),
    FORBIDDEN(2003, HttpStatus.FORBIDDEN, "You do not have access to this resource"),

    // 3000–3999 user
    EMAIL_ALREADY_REGISTERED(3001, HttpStatus.CONFLICT, "Email is already registered");

    // 4000 catalog (products, categories), 5000 cart and wishlist, 6000 checkout &
    // orders

    private final int code;
    private final HttpStatus status;
    private final String messageTemplate;
}