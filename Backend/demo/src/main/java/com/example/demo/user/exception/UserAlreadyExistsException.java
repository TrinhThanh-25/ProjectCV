package com.example.demo.user.exception;

import com.example.demo.common.exception.BusinessConflictException;

/** A username or email is already allocated to a user. */
public class UserAlreadyExistsException extends BusinessConflictException {

    public UserAlreadyExistsException(String message) {
        super(message);
    }

    public UserAlreadyExistsException(String message, Throwable cause) {
        super(message, cause);
    }
}
