package com.example.demo.ratelimit.policy;

import com.example.demo.ratelimit.model.RateLimitScope;
import java.time.Duration;

public record SlidingWindowPolicy(
    String id,
    RateLimitScope scope,
    int maxRequests,
    Duration window
) implements RateLimitPolicy {
    public SlidingWindowPolicy {
        RateLimitPolicy.validate(id, scope, window);
        if (maxRequests <= 0 || maxRequests == Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Sliding-window maximum must be between 1 and Integer.MAX_VALUE - 1");
        }
    }
}
