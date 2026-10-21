package com.example.demo.testdata.common;

import java.time.LocalDateTime;

public final class TimeTestData {

    public static final LocalDateTime PAST = LocalDateTime.of(2000, 1, 1, 0, 0);
    public static final LocalDateTime EVENT_TIME = LocalDateTime.of(2025, 1, 1, 12, 0);
    public static final LocalDateTime FUTURE = LocalDateTime.of(2999, 1, 1, 0, 0);

    private TimeTestData() {}
}
