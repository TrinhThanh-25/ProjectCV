package com.example.demo.catalog.exception;

import com.example.demo.common.exception.BusinessValidationException;

/** The requested quantity is missing or not positive. */
public class InvalidQuantityException extends BusinessValidationException {

    public InvalidQuantityException(String message) {
        super(message);
    }

    public InvalidQuantityException(String message, Throwable cause) {
        super(message, cause);
    }
}
