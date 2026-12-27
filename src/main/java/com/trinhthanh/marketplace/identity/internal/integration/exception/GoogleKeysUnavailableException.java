package com.trinhthanh.marketplace.identity.internal.integration.exception;

/** Google's signing keys could not be fetched, and none is cached for the token. */
public class GoogleKeysUnavailableException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public GoogleKeysUnavailableException(String reason, Throwable cause) {
        super(reason, cause);
    }
}
