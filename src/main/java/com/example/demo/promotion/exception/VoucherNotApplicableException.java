package com.example.demo.promotion.exception;

import com.example.demo.common.exception.BusinessValidationException;

/** The voucher does not apply to the current cart, checkout or order. */
public class VoucherNotApplicableException extends BusinessValidationException {

    public VoucherNotApplicableException(String message) {
        super(message);
    }

    public VoucherNotApplicableException(String message, Throwable cause) {
        super(message, cause);
    }
}
