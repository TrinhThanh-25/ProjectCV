package com.example.demo.ratelimit.model;

import com.example.demo.ratelimit.policy.RateLimitPolicy;
import java.util.Objects;

public record RateLimitRequest(String key, RateLimitPolicy policy) {
    public RateLimitRequest {
        Objects.requireNonNull(policy, "policy");
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("Rate-limit key is required");
        }
    }
}
