package com.example.shop.common.ratelimit;

public enum RateLimit {
    LOGIN_PER_IP,
    FAILED_LOGIN_PER_EMAIL,
    REGISTER_PER_IP,
    REFRESH_PER_IP,
    PASSWORD_CHANGE_PER_USER,
    CHECKOUT_PER_USER,
    DATA_REQUEST_PER_USER,
    UPLOAD_PER_USER,
    API_PER_IP
}
