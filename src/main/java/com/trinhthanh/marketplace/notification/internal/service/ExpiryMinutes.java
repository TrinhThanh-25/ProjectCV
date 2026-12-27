package com.trinhthanh.marketplace.notification.internal.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/** How many minutes an email tells the User they have left, rounded up and never below 1. */
final class ExpiryMinutes {

    private ExpiryMinutes() {}

    static long until(Instant expiresAt, Clock clock) {
        long seconds = Duration.between(clock.instant(), expiresAt).toSeconds();
        return Math.max(1, (seconds + 59) / 60);
    }
}
