package com.example.demo.order.exception;

import com.example.demo.common.exception.BusinessConflictException;

/** The current order status does not permit payment. */
public class OrderNotPayableException extends BusinessConflictException {

    public OrderNotPayableException(String message) {
        super(message);
    }

    public OrderNotPayableException(String message, Throwable cause) {
        super(message, cause);
    }
}
