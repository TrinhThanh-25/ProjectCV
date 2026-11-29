package com.example.demo.ratelimit.algorithm;

import com.example.demo.ratelimit.model.RateLimitDecision;
import com.example.demo.ratelimit.policy.TokenBucketPolicy;
import java.math.BigInteger;
import java.time.Duration;

public class TokenBucketRateLimiter implements RateLimitAlgorithm<TokenBucketPolicy> {

    @Override
    public Transition consume(TokenBucketPolicy policy, State previous, long now) {
        BigInteger unit = BigInteger.valueOf(policy.refillPeriod().toNanos());
        BigInteger refill = BigInteger.valueOf(policy.refillTokens());
        BigInteger capacity = unit.multiply(BigInteger.valueOf(policy.capacity()));
        BigInteger available = capacity;

        if (previous instanceof Bucket bucket) {
            long elapsed = now - bucket.updatedAt();
            available = bucket.credit().add(refill.multiply(BigInteger.valueOf(elapsed))).min(capacity);
        }

        RateLimitDecision decision;
        if (available.compareTo(unit) >= 0) {
            available = available.subtract(unit);
            decision = RateLimitDecision.allowed(available.divide(unit).longValueExact());
        } else {
            long wait = nanosToRefill(unit.subtract(available), refill).longValueExact();
            decision = RateLimitDecision.rejected(policy.id(), Duration.ofNanos(wait));
        }

        long expiresIn = nanosToRefill(capacity.subtract(available), refill)
            .min(BigInteger.valueOf(Long.MAX_VALUE)).longValueExact();
        return new Transition(new Bucket(available, now), decision, expiresIn);
    }

    private BigInteger nanosToRefill(BigInteger credit, BigInteger refill) {
        return credit.add(refill).subtract(BigInteger.ONE).divide(refill);
    }

    private record Bucket(BigInteger credit, long updatedAt) implements State {
        @Override
        public int weight() {
            return 1;
        }
    }
}
