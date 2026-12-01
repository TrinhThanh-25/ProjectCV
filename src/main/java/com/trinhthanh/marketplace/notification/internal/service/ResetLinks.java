package com.trinhthanh.marketplace.notification.internal.service;

/** Builds the Reset link of an email: {@code <frontend base URL>/reset-password?token=…}. */
public final class ResetLinks {

    private final String baseUrl;

    /** {@code baseUrl} is the frontend address, without a trailing slash. */
    public ResetLinks(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    /** The token is URL-safe base64, so it needs no escaping in a link. */
    String linkFor(String token) {
        return baseUrl + "/reset-password?token=" + token;
    }
}
