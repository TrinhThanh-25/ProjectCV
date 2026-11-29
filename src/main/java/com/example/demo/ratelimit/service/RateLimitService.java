package com.example.demo.ratelimit.service;

import com.example.demo.ratelimit.model.RateLimitContext;
import com.example.demo.ratelimit.model.RateLimitDecision;
import com.example.demo.ratelimit.model.RateLimitStage;
import com.example.demo.ratelimit.resolver.RateLimitPolicyResolver;
import com.example.demo.ratelimit.store.RateLimitStore;
import com.example.demo.ratelimit.store.RateLimitStoreUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class RateLimitService {

    private static final Logger log = LoggerFactory.getLogger(RateLimitService.class);

    private final RateLimitStore store;
    private final RateLimitPolicyResolver policies;

    public RateLimitService(RateLimitStore store, RateLimitPolicyResolver policies) {
        this.store = store;
        this.policies = policies;
    }

    public RateLimitDecision evaluate(RateLimitContext context, RateLimitStage stage) {
        long remaining = Long.MAX_VALUE;
        for (var request : policies.resolve(context, stage)) {
            RateLimitDecision decision;
            try {
                decision = store.consume(request);
            } catch (RuntimeException exception) {
                log.error("Rate-limit store failed", exception);
                throw new RateLimitStoreUnavailableException(exception);
            }
            if (!decision.allowed()) {
                return decision;
            }
            remaining = Math.min(remaining, decision.remaining());
        }
        return RateLimitDecision.allowed(remaining);
    }
}
