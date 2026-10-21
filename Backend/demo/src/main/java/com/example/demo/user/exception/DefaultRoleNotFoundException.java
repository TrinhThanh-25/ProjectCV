package com.example.demo.user.exception;

import com.example.demo.common.exception.DataConsistencyException;

/** The mandatory default user role has not been configured. */
public class DefaultRoleNotFoundException extends DataConsistencyException {

    public DefaultRoleNotFoundException(String message) {
        super(message);
    }

    public DefaultRoleNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
