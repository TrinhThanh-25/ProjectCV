package com.example.demo.auth.oauth2.exception;

import com.example.demo.common.exception.BusinessConflictException;

/** A social account conflicts with a different local user. */
public class SocialAccountConflictException extends BusinessConflictException {

    public SocialAccountConflictException(String message) {
        super(message);
    }

    public SocialAccountConflictException(String message, Throwable cause) {
        super(message, cause);
    }
}
