package com.example.demo.engagement.exception;

import com.example.demo.common.exception.BusinessConflictException;

/** The order item status does not permit a review. */
public class OrderItemNotReviewableException extends BusinessConflictException {

    public OrderItemNotReviewableException(String message) {
        super(message);
    }

    public OrderItemNotReviewableException(String message, Throwable cause) {
        super(message, cause);
    }
}
