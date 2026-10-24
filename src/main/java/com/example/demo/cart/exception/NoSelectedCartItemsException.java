package com.example.demo.cart.exception;

import com.example.demo.common.exception.BusinessValidationException;

/** No cart items have been selected for the operation. */
public class NoSelectedCartItemsException extends BusinessValidationException {

    public NoSelectedCartItemsException(String message) {
        super(message);
    }

    public NoSelectedCartItemsException(String message, Throwable cause) {
        super(message, cause);
    }
}
