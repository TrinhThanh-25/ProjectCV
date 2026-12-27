package com.trinhthanh.marketplace.identity.internal.integration;

import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The claims of a Google ID token whose signature has been checked. Nothing else about it has: the issuer, audience,
 * expiry and {@code email_verified} are for the caller to check. {@code emailVerified} is false when Google did not say.
 */
public record GoogleIdToken(
        @Nullable String issuer,
        List<String> audience,
        @Nullable Instant expiresAt,
        @Nullable String subject,
        @Nullable String email,
        boolean emailVerified,
        @Nullable String name) {

    public GoogleIdToken {
        audience = List.copyOf(audience);
    }
}
