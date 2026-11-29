package com.example.demo.ratelimit.policy;

import com.example.demo.ratelimit.model.RateLimitScope;
import java.time.Duration;

public record TokenBucketPolicy(
    String id,
    RateLimitScope scope,
    long capacity,
    long refillTokens,
    Duration refillPeriod
) implements RateLimitPolicy {
    public TokenBucketPolicy {
        RateLimitPolicy.validate(id, scope, refillPeriod);
        if (capacity <= 0 || refillTokens <= 0) {
            throw new IllegalArgumentException("Bucket capacity and refill tokens must be positive");
        }
    }
}
