package com.example.demo.ratelimit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.demo.ratelimit.model.RateLimitRequest;
import com.example.demo.ratelimit.model.RateLimitScope;
import com.example.demo.ratelimit.policy.SlidingWindowPolicy;
import com.example.demo.ratelimit.policy.TokenBucketPolicy;
import com.example.demo.ratelimit.store.CaffeineRateLimitStore;
import java.time.Duration;
import java.util.ArrayList;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class RateLimitStoreTest {

    private final AtomicLong nanos = new AtomicLong();
    private final CaffeineRateLimitStore store = new CaffeineRateLimitStore(1000, nanos::get);

    @Test
    void tokenBucketShouldRefillContinuouslyAndRoundRetryUp() {
        var bucket = new TokenBucketPolicy("ip", RateLimitScope.IP, 2, 3, Duration.ofNanos(10));
        var request = new RateLimitRequest("first", bucket);
        assertEquals(1, store.consume(request).remaining());
        assertEquals(0, store.consume(request).remaining());
        var rejection = store.consume(request);
        assertFalse(rejection.allowed());
        assertEquals("ip", rejection.rejectedPolicyId().orElseThrow());
        assertEquals(Duration.ofNanos(4), rejection.retryAfter());

        nanos.set(3);
        assertEquals(Duration.ofNanos(1), store.consume(request).retryAfter());
        nanos.set(4);
        assertTrue(store.consume(request).allowed());
        assertEquals(1, store.consume(new RateLimitRequest("second", bucket)).remaining());
    }

    @Test
    void slidingWindowShouldExpireEachRequestAtItsOwnBoundary() {
        var window = new SlidingWindowPolicy("user", RateLimitScope.USER, 2, Duration.ofNanos(10));
        var request = new RateLimitRequest("one", window);
        assertTrue(store.consume(request).allowed());
        nanos.set(4);
        assertTrue(store.consume(request).allowed());
        nanos.set(9);
        assertEquals(Duration.ofNanos(1), store.consume(request).retryAfter());
        nanos.set(10);
        assertTrue(store.consume(request).allowed());
        assertEquals(Duration.ofNanos(4), store.consume(request).retryAfter());
        nanos.set(14);
        assertTrue(store.consume(request).allowed());
    }

    @Test
    void concurrentRequestsShouldOnlyConsumeAvailableQuota() throws Exception {
        var bucket = new TokenBucketPolicy("bucket", RateLimitScope.GLOBAL, 10, 1, Duration.ofMinutes(1));
        var window = new SlidingWindowPolicy("window", RateLimitScope.GLOBAL, 10, Duration.ofMinutes(1));
        var first = new RateLimitRequest("bucket-key", bucket);
        var second = new RateLimitRequest("window-key", window);
        var jobs = new ArrayList<Callable<Boolean>>();
        for (int attempt = 0; attempt < 100; attempt++) {
            jobs.add(() -> store.consume(first).allowed());
            jobs.add(() -> store.consume(second).allowed());
        }

        try (var executor = Executors.newFixedThreadPool(12)) {
            var results = executor.invokeAll(jobs, 10, TimeUnit.SECONDS);
            int bucketAccepted = 0;
            int windowAccepted = 0;
            for (int index = 0; index < results.size(); index += 2) {
                if (results.get(index).get()) {
                    bucketAccepted++;
                }
                if (results.get(index + 1).get()) {
                    windowAccepted++;
                }
            }
            assertEquals(10, bucketAccepted);
            assertEquals(10, windowAccepted);
        }
    }
}
