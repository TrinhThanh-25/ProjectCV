package com.example.demo.common.exception;

/** Required internal data or entity relationships are inconsistent. */
public class DataConsistencyException extends RuntimeException {

    public DataConsistencyException(String message) {
        super(message);
    }

    public DataConsistencyException(String message, Throwable cause) {
        super(message, cause);
    }
}
