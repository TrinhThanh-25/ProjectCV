package com.example.demo.payment.exception;

import com.example.demo.common.exception.BusinessConflictException;

/** The payment status does not permit completion or another attempt. */
public class InvalidPaymentStateException extends BusinessConflictException {

    public InvalidPaymentStateException(String message) {
        super(message);
    }

    public InvalidPaymentStateException(String message, Throwable cause) {
        super(message, cause);
    }
}
