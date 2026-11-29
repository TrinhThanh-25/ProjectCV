package com.example.demo.ratelimit.store;

import com.example.demo.ratelimit.model.RateLimitDecision;
import com.example.demo.ratelimit.model.RateLimitRequest;

public interface RateLimitStore {
    RateLimitDecision consume(RateLimitRequest request);
}
