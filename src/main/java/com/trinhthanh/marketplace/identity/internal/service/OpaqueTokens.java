package com.trinhthanh.marketplace.identity.internal.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Makes opaque random tokens (Refresh tokens, Reset link tokens) and hashes them for storage: 256 random bits, and
 * SHA-256 of them. A plain hash is enough, unlike for a 6-digit code, because the token cannot be guessed or reversed
 * (security.md#login-and-account, security.md#refresh-token).
 */
public final class OpaqueTokens {

    private static final int BYTES = 32;
    private static final SecureRandom RANDOM = new SecureRandom();

    private OpaqueTokens() {}

    /** 256 secure random bits, URL-safe, so it can sit in a link as it is. Only the hash of it is ever stored. */
    public static String generate() {
        byte[] bytes = new byte[BYTES];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** SHA-256 in hex. */
    public static String hash(String token) {
        try {
            return HexFormat.of()
                    .formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
