package com.example.shop.payment;

import com.example.shop.common.exception.AppException;
import com.example.shop.common.exception.ErrorCode;

public class PaymentOutcomeUnknownException extends AppException {
    public PaymentOutcomeUnknownException() {
        super(ErrorCode.PAYMENT_PROVIDER_ERROR);
    }
}
