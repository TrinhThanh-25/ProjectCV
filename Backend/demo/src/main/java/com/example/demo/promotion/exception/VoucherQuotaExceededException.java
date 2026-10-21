package com.example.demo.promotion.exception;

import com.example.demo.common.exception.BusinessConflictException;

/** The shared or user-specific voucher allocation has been exhausted. */
public class VoucherQuotaExceededException extends BusinessConflictException {

    public VoucherQuotaExceededException(String message) {
        super(message);
    }

    public VoucherQuotaExceededException(String message, Throwable cause) {
        super(message, cause);
    }
}
