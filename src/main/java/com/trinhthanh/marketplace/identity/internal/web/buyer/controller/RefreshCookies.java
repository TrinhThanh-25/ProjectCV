package com.trinhthanh.marketplace.identity.internal.web.buyer.controller;

import com.trinhthanh.marketplace.identity.internal.service.session.IssuedTokens;
import com.trinhthanh.marketplace.identity.internal.web.buyer.response.TokenResponse;
import java.time.Duration;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;

/** The refresh token cookie of a browser client (security.md#token-delivery) and the client-type switch. */
final class RefreshCookies {

    static final String NAME = "refresh_token";
    static final String CLIENT_TYPE_HEADER = "X-Client-Type";

    private static final String PATH = "/api/v1/auth/refresh";
    private static final Duration LIFETIME = Duration.ofDays(30);

    private RefreshCookies() {}

    /** {@code X-Client-Type: mobile} selects mobile delivery. A missing header or any other value is a browser. */
    static boolean isMobile(@Nullable String clientType) {
        return "mobile".equals(clientType);
    }

    /** A {@code Set-Cookie} value that sets the token. */
    static String issue(String refreshToken) {
        return cookie(refreshToken, LIFETIME);
    }

    /** A {@code Set-Cookie} value that removes the cookie. */
    static String clear() {
        return cookie("", Duration.ZERO);
    }

    /** The response of a call that issues tokens: a browser gets the Refresh token as the cookie, a mobile client in the body. */
    static ResponseEntity<TokenResponse> deliver(HttpStatus status, IssuedTokens tokens, boolean mobile) {
        ResponseEntity.BodyBuilder response = ResponseEntity.status(status);
        if (!mobile) {
            response.header(HttpHeaders.SET_COOKIE, issue(tokens.refreshToken()));
        }
        return response.body(TokenResponse.from(tokens, mobile));
    }

    private static String cookie(String value, Duration maxAge) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path(PATH)
                .maxAge(maxAge)
                .build()
                .toString();
    }
}
