package com.example.shop.common.exception;

import lombok.Getter;

@Getter
public class AppException extends RuntimeException {
    private final ErrorCode errorCode;

    public AppException(ErrorCode errorCode, Object... args) {
        super(errorCode.getMessageTemplate().formatted(args));
        this.errorCode = errorCode;
    }
}