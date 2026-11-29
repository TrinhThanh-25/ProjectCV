package com.example.demo.common.exception;

public class FilterValidationException extends BusinessValidationException {
    private final String field;

    public FilterValidationException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
