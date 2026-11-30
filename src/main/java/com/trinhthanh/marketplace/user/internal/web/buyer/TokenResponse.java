package com.trinhthanh.marketplace.user.internal.web.buyer;

import org.jspecify.annotations.Nullable;

/**
 * What login, register and refresh return. {@code refreshToken} is filled for a mobile client only. A browser gets it
 * as a cookie, so for a browser the field is {@code null} (api.md#payloads).
 */
public record TokenResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        @Nullable String refreshToken) {}
