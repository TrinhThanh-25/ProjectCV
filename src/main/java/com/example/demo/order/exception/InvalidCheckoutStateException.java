package com.example.demo.order.exception;

import com.example.demo.common.exception.DataConsistencyException;

/** Checkout data or its persisted order relationships are incomplete. */
public class InvalidCheckoutStateException extends DataConsistencyException {

    public InvalidCheckoutStateException(String message) {
        super(message);
    }

    public InvalidCheckoutStateException(String message, Throwable cause) {
        super(message, cause);
    }
}
