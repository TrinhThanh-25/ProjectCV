package com.example.demo.auth.oauth2.exception;

import com.example.demo.common.exception.DataConsistencyException;

/** A social account is missing identity or linked user data. */
public class InvalidSocialAccountStateException extends DataConsistencyException {

    public InvalidSocialAccountStateException(String message) {
        super(message);
    }

    public InvalidSocialAccountStateException(String message, Throwable cause) {
        super(message, cause);
    }
}
