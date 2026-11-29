package com.example.demo.ratelimit.model;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

public record RateLimitDecision(
    Optional<String> rejectedPolicyId,
    long remaining,
    Duration retryAfter
) {
    public RateLimitDecision {
        Objects.requireNonNull(rejectedPolicyId, "rejectedPolicyId");
        Objects.requireNonNull(retryAfter, "retryAfter");
        if (rejectedPolicyId.isPresent()) {
            if (rejectedPolicyId.get().isBlank() || remaining != 0
                || retryAfter.isZero() || retryAfter.isNegative()) {
                throw new IllegalArgumentException("A rejection requires a policy and positive retry delay");
            }
        } else if (remaining < 0 || !retryAfter.isZero()) {
            throw new IllegalArgumentException("An allowed decision requires valid quota and zero retry delay");
        }
    }

    public boolean allowed() {
        return rejectedPolicyId.isEmpty();
    }

    public static RateLimitDecision allowed(long remaining) {
        return new RateLimitDecision(Optional.empty(), remaining, Duration.ZERO);
    }

    public static RateLimitDecision rejected(String policyId, Duration retryAfter) {
        return new RateLimitDecision(Optional.of(policyId), 0, retryAfter);
    }
}
