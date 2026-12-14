package com.trinhthanh.marketplace.identity.internal.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The secret that keys the hash of Verification codes (security.md#secrets). It comes from the environment and is never
 * committed. Under {@code local} it is a fake value from {@code .env.example}.
 */
@ConfigurationProperties("marketplace.verification")
public record VerificationProperties(String codeSecret) {

    private static final int MIN_LENGTH = 32;

    public VerificationProperties {
        if (codeSecret == null || codeSecret.strip().length() < MIN_LENGTH) {
            throw new IllegalStateException("marketplace.verification.code-secret must be set, at least " + MIN_LENGTH
                    + " characters (see .env.example)");
        }
    }
}
