package com.example.shop.common.ratelimit;

import java.time.Duration;

import com.example.shop.common.exception.AppException;
import com.example.shop.common.exception.ErrorCode;

import lombok.Getter;

@Getter
public class TooManyRequestsException extends AppException {
    private final long retryAfterSeconds;

    public TooManyRequestsException(Duration untilWindowEnds) {
        super(ErrorCode.TOO_MANY_REQUESTS);
        this.retryAfterSeconds = Math.max(1, untilWindowEnds.plusNanos(999_999_999).toSeconds());
    }
}
