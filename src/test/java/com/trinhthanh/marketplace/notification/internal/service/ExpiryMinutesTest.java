package com.trinhthanh.marketplace.notification.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ExpiryMinutesTest {

    private static final Instant NOW = Instant.parse("2026-12-04T08:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Test
    @DisplayName("Whole minutes are shown as they are")
    void wholeMinutes() {
        // given / when / then
        assertThat(ExpiryMinutes.until(NOW.plusSeconds(30 * 60), CLOCK)).isEqualTo(30);
    }

    @Test
    @DisplayName("A part minute rounds up, so the email never promises less time than is left")
    void partMinuteRoundsUp() {
        // given / when / then
        assertThat(ExpiryMinutes.until(NOW.plusSeconds(4 * 60 + 1), CLOCK)).isEqualTo(5);
    }

    @Test
    @DisplayName("At or past expiry the email still says 1 minute")
    void neverBelowOne() {
        // given / when / then
        assertThat(ExpiryMinutes.until(NOW, CLOCK)).isEqualTo(1);
        assertThat(ExpiryMinutes.until(NOW.minusSeconds(90), CLOCK)).isEqualTo(1);
    }
}
