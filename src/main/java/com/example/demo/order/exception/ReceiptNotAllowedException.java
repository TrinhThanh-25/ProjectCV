package com.example.demo.order.exception;

import com.example.demo.common.exception.BusinessConflictException;

public class ReceiptNotAllowedException extends BusinessConflictException {
    public ReceiptNotAllowedException(String message) {
        super(message);
    }
}
