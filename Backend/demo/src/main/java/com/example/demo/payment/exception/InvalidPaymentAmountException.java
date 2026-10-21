package com.example.demo.payment.exception;

import com.example.demo.common.exception.DataConsistencyException;

/** An internally calculated payment amount is invalid. */
public class InvalidPaymentAmountException extends DataConsistencyException {

    public InvalidPaymentAmountException(String message) {
        super(message);
    }

    public InvalidPaymentAmountException(String message, Throwable cause) {
        super(message, cause);
    }
}
