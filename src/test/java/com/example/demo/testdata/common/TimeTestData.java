package com.example.demo.testdata.common;

import java.time.Instant;

public final class TimeTestData {

    public static final Instant PAST = Instant.parse("1999-12-31T17:00:00Z");
    public static final Instant EVENT_TIME = Instant.parse("2025-01-01T05:00:00Z");
    public static final Instant FUTURE = Instant.parse("2998-12-31T17:00:00Z");

    private TimeTestData() {}
}
