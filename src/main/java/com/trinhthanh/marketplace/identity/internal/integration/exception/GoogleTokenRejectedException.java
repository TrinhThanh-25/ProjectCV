package com.trinhthanh.marketplace.identity.internal.integration.exception;

/** The ID token is malformed, or its signature is not one of Google's. */
public class GoogleTokenRejectedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public GoogleTokenRejectedException(String reason) {
        super(reason);
    }
}
