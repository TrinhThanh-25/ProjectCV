package com.example.demo.catalog.exception;

import com.example.demo.common.exception.DataConsistencyException;

/** A product variant has an invalid persisted price. */
public class InvalidProductPriceException extends DataConsistencyException {

    public InvalidProductPriceException(String message) {
        super(message);
    }

    public InvalidProductPriceException(String message, Throwable cause) {
        super(message, cause);
    }
}
