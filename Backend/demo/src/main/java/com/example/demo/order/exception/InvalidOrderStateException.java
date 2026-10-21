package com.example.demo.order.exception;

import com.example.demo.common.exception.DataConsistencyException;

/** Required order data or entity relationships are inconsistent. */
public class InvalidOrderStateException extends DataConsistencyException {

    public InvalidOrderStateException(String message) {
        super(message);
    }

    public InvalidOrderStateException(String message, Throwable cause) {
        super(message, cause);
    }
}
