package com.example.demo.order.exception;

import com.example.demo.common.exception.DataConsistencyException;

/** Internally calculated order totals or discount allocations are invalid. */
public class InvalidOrderTotalException extends DataConsistencyException {

    public InvalidOrderTotalException(String message) {
        super(message);
    }

    public InvalidOrderTotalException(String message, Throwable cause) {
        super(message, cause);
    }
}
