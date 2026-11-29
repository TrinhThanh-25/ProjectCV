package com.example.demo.ratelimit.store;

import com.example.demo.ratelimit.algorithm.RateLimitAlgorithm;
import com.example.demo.ratelimit.algorithm.SlidingWindowRateLimiter;
import com.example.demo.ratelimit.algorithm.TokenBucketRateLimiter;
import com.example.demo.ratelimit.model.RateLimitDecision;
import com.example.demo.ratelimit.model.RateLimitRequest;
import com.example.demo.ratelimit.policy.SlidingWindowPolicy;
import com.example.demo.ratelimit.policy.TokenBucketPolicy;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Expiry;
import com.github.benmanes.caffeine.cache.Ticker;
import java.time.Duration;

public class CaffeineRateLimitStore implements RateLimitStore {

    private final TokenBucketRateLimiter tokenBucket = new TokenBucketRateLimiter();
    private final SlidingWindowRateLimiter slidingWindow = new SlidingWindowRateLimiter();
    private final Cache<String, RateLimitAlgorithm.Transition> cache;
    private final Ticker ticker;

    public CaffeineRateLimitStore(int maximumWeight, Ticker ticker) {
        this.ticker = ticker;
        cache = Caffeine.newBuilder()
            .maximumWeight(maximumWeight)
            .weigher((String key, RateLimitAlgorithm.Transition entry) -> entry.state().weight())
            .ticker(ticker)
            .expireAfter(Expiry.writing((String key, RateLimitAlgorithm.Transition entry) ->
                Duration.ofNanos(entry.expiresInNanos())))
            .build();
    }

    @Override
    public RateLimitDecision consume(RateLimitRequest request) {
        RateLimitAlgorithm.Transition transition = cache.asMap().compute(request.key(), (key, previous) -> {
            RateLimitAlgorithm.State state = previous == null ? null : previous.state();
            long now = ticker.read();
            return switch (request.policy()) {
                case TokenBucketPolicy policy -> tokenBucket.consume(policy, state, now);
                case SlidingWindowPolicy policy -> slidingWindow.consume(policy, state, now);
            };
        });
        return transition.decision();
    }
}
