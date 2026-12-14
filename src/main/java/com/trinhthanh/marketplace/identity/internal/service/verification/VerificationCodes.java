package com.trinhthanh.marketplace.identity.internal.service.verification;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Makes 6-digit Verification codes and hashes them for storage. The hash is an HMAC-SHA256 with a server-side secret,
 * never a plain hash: there are only a million codes, so a plain hash of one is reversed in milliseconds, and the
 * secret is what keeps a leaked table from giving the codes away (security.md#login-and-account).
 */
public final class VerificationCodes {

    private static final String HMAC = "HmacSHA256";
    private static final int BOUND = 1_000_000;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SecretKeySpec key;

    public VerificationCodes(String secret) {
        this.key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC);
    }

    /** Six digits, zero-padded, from a secure random source. */
    String generate() {
        return "%06d".formatted(RANDOM.nextInt(BOUND));
    }

    /** HMAC-SHA256 in hex. */
    String hash(String code) {
        try {
            Mac mac = Mac.getInstance(HMAC);
            mac.init(key);
            return HexFormat.of().formatHex(mac.doFinal(code.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 is not available", e);
        }
    }

    /** Compares in constant time, so the answer time does not tell how much of a guess was right. */
    boolean matches(String code, String storedHash) {
        return MessageDigest.isEqual(
                hash(code).getBytes(StandardCharsets.UTF_8), storedHash.getBytes(StandardCharsets.UTF_8));
    }
}
