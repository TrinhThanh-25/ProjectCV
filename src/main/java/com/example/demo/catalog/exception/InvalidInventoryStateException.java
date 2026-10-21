package com.example.demo.catalog.exception;

import com.example.demo.common.exception.DataConsistencyException;

/** Inventory is missing or its reserved quantity is inconsistent. */
public class InvalidInventoryStateException extends DataConsistencyException {

    public InvalidInventoryStateException(String message) {
        super(message);
    }

    public InvalidInventoryStateException(String message, Throwable cause) {
        super(message, cause);
    }
}
