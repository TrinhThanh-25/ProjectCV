package com.trinhthanh.marketplace.platform.internal.config;

import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Verification keys for access tokens (security.md#access-token). {@code publicKeys} maps a {@code kid} to an X.509
 * PEM public key, inline or as a resource location. Several entries let a new key be introduced before the old one is
 * retired. {@code issuer}, when set, must match the {@code iss} claim.
 */
@ConfigurationProperties("marketplace.security.jwt")
public record JwtProperties(
        @DefaultValue Map<String, String> publicKeys,
        @Nullable String issuer) {

    public JwtProperties {
        publicKeys = Map.copyOf(publicKeys);
    }
}
