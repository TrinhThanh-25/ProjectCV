package com.trinhthanh.marketplace.identity.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class UuidV7Test {

    @Test
    @DisplayName("The ID is version 7 with the RFC 9562 variant")
    void versionAndVariant() {
        // given / when
        UUID id = UuidV7.at(Instant.parse("2026-12-04T08:00:00Z"));

        // then
        assertThat(id.version()).isEqualTo(7);
        assertThat(id.variant()).isEqualTo(2);
    }

    @Test
    @DisplayName("The first 48 bits are the Unix milliseconds, so later IDs sort after earlier ones")
    void timeOrdered() {
        // given
        Instant earlier = Instant.parse("2026-12-04T08:00:00.001Z");
        Instant later = earlier.plusMillis(1);

        // when
        UUID first = UuidV7.at(earlier);
        UUID second = UuidV7.at(later);

        // then
        assertThat(first.getMostSignificantBits() >>> 16).isEqualTo(earlier.toEpochMilli());
        assertThat(second.toString()).isGreaterThan(first.toString());
    }
}
