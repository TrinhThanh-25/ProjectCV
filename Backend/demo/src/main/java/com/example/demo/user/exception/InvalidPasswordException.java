package com.example.demo.user.exception;

import com.example.demo.common.exception.BusinessValidationException;

/** The proposed password does not satisfy the password policy. */
public class InvalidPasswordException extends BusinessValidationException {

    public InvalidPasswordException(String message) {
        super(message);
    }

    public InvalidPasswordException(String message, Throwable cause) {
        super(message, cause);
    }
}
