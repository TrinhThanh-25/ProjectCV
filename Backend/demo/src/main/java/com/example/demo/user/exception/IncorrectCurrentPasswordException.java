package com.example.demo.user.exception;

import com.example.demo.common.exception.BusinessValidationException;

/** The current password supplied by the user is incorrect. */
public class IncorrectCurrentPasswordException extends BusinessValidationException {

    public IncorrectCurrentPasswordException(String message) {
        super(message);
    }

    public IncorrectCurrentPasswordException(String message, Throwable cause) {
        super(message, cause);
    }
}
