package com.example.demo.promotion.exception;

import com.example.demo.common.exception.BusinessConflictException;

/** An order or checkout has already consumed a different voucher. */
public class VoucherRedemptionConflictException extends BusinessConflictException {

    public VoucherRedemptionConflictException(String message) {
        super(message);
    }

    public VoucherRedemptionConflictException(String message, Throwable cause) {
        super(message, cause);
    }
}
