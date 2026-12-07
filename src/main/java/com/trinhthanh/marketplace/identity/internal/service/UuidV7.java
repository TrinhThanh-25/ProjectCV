package com.trinhthanh.marketplace.identity.internal.service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.UUID;

/**
 * Makes UUIDv7 primary keys in the application (persistence.md), for rows written by a native statement that cannot go
 * through the entity's generator. The layout is RFC 9562: 48 bits of Unix milliseconds, then the version, then random
 * bits.
 */
public final class UuidV7 {

    private static final SecureRandom RANDOM = new SecureRandom();

    private UuidV7() {}

    /** A new UUIDv7 whose time part is {@code at}. */
    public static UUID at(Instant at) {
        long millis = at.toEpochMilli();
        long randA = RANDOM.nextInt(1 << 12);
        long mostSignificant = (millis << 16) | (0x7L << 12) | randA;
        long leastSignificant = (RANDOM.nextLong() & 0x3FFF_FFFF_FFFF_FFFFL) | 0x8000_0000_0000_0000L;
        return new UUID(mostSignificant, leastSignificant);
    }
}
