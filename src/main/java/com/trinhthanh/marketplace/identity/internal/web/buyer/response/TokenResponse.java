package com.trinhthanh.marketplace.identity.internal.web.buyer.response;

import com.trinhthanh.marketplace.identity.internal.service.session.IssuedTokens;
import org.jspecify.annotations.Nullable;

/**
 * What login, register and refresh return. {@code refreshToken} is filled for a mobile client only. A browser gets it
 * as a cookie, so for a browser the field is {@code null} (api.md#payloads).
 */
public record TokenResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        @Nullable String refreshToken) {

    private static final String BEARER = "Bearer";

    /** {@code includeRefreshToken} is true for a mobile client, which has no cookie to carry it. */
    public static TokenResponse from(IssuedTokens tokens, boolean includeRefreshToken) {
        return new TokenResponse(
                tokens.accessToken(), BEARER, tokens.expiresIn(), includeRefreshToken ? tokens.refreshToken() : null);
    }
}
