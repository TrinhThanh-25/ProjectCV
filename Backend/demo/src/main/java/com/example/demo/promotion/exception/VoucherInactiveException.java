package com.example.demo.promotion.exception;

import com.example.demo.common.exception.BusinessValidationException;

/** The voucher is outside its active validity period. */
public class VoucherInactiveException extends BusinessValidationException {

    public VoucherInactiveException(String message) {
        super(message);
    }

    public VoucherInactiveException(String message, Throwable cause) {
        super(message, cause);
    }
}
