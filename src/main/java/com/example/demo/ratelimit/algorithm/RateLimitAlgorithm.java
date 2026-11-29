package com.example.demo.ratelimit.algorithm;

import com.example.demo.ratelimit.model.RateLimitDecision;
import com.example.demo.ratelimit.policy.RateLimitPolicy;

public interface RateLimitAlgorithm<P extends RateLimitPolicy> {

    Transition consume(P policy, State previous, long now);

    interface State {
        int weight();
    }

    record Transition(State state, RateLimitDecision decision, long expiresInNanos) {}
}
