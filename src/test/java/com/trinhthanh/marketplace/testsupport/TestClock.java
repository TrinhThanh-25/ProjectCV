package com.trinhthanh.marketplace.testsupport;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The application {@link Clock} in integration tests: it starts at {@link TestInfrastructure#NOW}, can be advanced by
 * a duration, and is reset to {@code NOW} after every test by {@link TestClockResetListener}.
 */
public final class TestClock extends Clock {

    private final AtomicReference<Instant> now = new AtomicReference<>(TestInfrastructure.NOW);

    /** Moves time forward by {@code duration}. */
    public void advance(Duration duration) {
        now.updateAndGet(current -> current.plus(duration));
    }

    /** Puts the clock back at {@link TestInfrastructure#NOW}. */
    public void reset() {
        now.set(TestInfrastructure.NOW);
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return Clock.fixed(now.get(), zone);
    }

    @Override
    public Instant instant() {
        return now.get();
    }
}
