package com.example.demo.user.exception;

import com.example.demo.common.exception.BusinessValidationException;

/** The new password reuses the current password. */
public class PasswordReuseException extends BusinessValidationException {

    public PasswordReuseException(String message) {
        super(message);
    }

    public PasswordReuseException(String message, Throwable cause) {
        super(message, cause);
    }
}
