package com.trinhthanh.marketplace.platform.internal.config;

import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The access-token keys (security.md#secrets). {@code publicKeys} maps a {@code kid} to an X.509 PEM public key and
 * {@code privateKeys} maps a {@code kid} to a PKCS#8 PEM private key, each inline or as a resource location. Every
 * listed key verifies; only the {@code activeKid} signs, so a new key can be introduced before the old one is retired.
 * When exactly one private key is configured, it is the active one. {@code issuer}, when set, must match the
 * {@code iss} claim of a token.
 */
@ConfigurationProperties("marketplace.security.jwt")
public record JwtProperties(
        @DefaultValue Map<String, String> publicKeys,
        @DefaultValue Map<String, String> privateKeys,
        @Nullable String activeKid,
        @Nullable String issuer) {

    public JwtProperties {
        publicKeys = Map.copyOf(publicKeys);
        privateKeys = Map.copyOf(privateKeys);
    }
}
