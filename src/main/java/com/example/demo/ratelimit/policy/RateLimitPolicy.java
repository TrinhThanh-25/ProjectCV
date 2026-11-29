package com.example.demo.ratelimit.policy;

import com.example.demo.ratelimit.model.RateLimitScope;
import java.time.Duration;
import java.util.Objects;

public sealed interface RateLimitPolicy permits TokenBucketPolicy, SlidingWindowPolicy {

    String id();

    RateLimitScope scope();

    static void validate(String id, RateLimitScope scope, Duration duration) {
        Objects.requireNonNull(scope, "scope");
        if (id == null || id.isBlank() || duration == null || duration.isZero() || duration.isNegative()) {
            throw new IllegalArgumentException("Rate-limit policy requires an ID and a positive duration");
        }
        try {
            duration.toNanos();
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException("Rate-limit duration is too large", exception);
        }
    }
}
