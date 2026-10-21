package com.example.demo.catalog.exception;

import com.example.demo.common.exception.BusinessConflictException;

/** The requested quantity exceeds stock available for the operation. */
public class InsufficientStockException extends BusinessConflictException {

    public InsufficientStockException(String message) {
        super(message);
    }

    public InsufficientStockException(String message, Throwable cause) {
        super(message, cause);
    }
}
