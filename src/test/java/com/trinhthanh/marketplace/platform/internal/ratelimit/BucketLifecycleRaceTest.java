package com.trinhthanh.marketplace.platform.internal.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.platform.internal.config.properties.RateLimitProperties;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Audit tests (auth-concurrency-audit) for the real {@link Bucket4jRateLimiter}: RAT-01/02/08/09/14. The bucket
 * purge-vs-consume interleaving (Scenario F) has no seam between the map lookup and the token consumption, so the
 * race is attempted by a bounded STRESS test: a pass does not prove the limiter is race free, a fail does prove it.
 */
class BucketLifecycleRaceTest {

    private static Bucket4jRateLimiter limiter(int requests) {
        return new Bucket4jRateLimiter(
                new RateLimitProperties(Map.of("login", new RateLimitProperties.Limit(requests, Duration.ofDays(1)))));
    }

    private static boolean granted(Bucket4jRateLimiter limiter, String key) {
        try {
            limiter.limit("login").take(key);
            return true;
        } catch (DomainException e) {
            return false;
        }
    }

    @Test
    @DisplayName("RAT-01/02/14: many threads on one key are granted exactly the capacity")
    void concurrentCallersGetExactlyTheCapacity() throws Exception {
        // given
        Bucket4jRateLimiter limiter = limiter(10);
        ExecutorService pool = Executors.newFixedThreadPool(40);
        try {
            CyclicBarrier start = new CyclicBarrier(40);
            AtomicInteger grants = new AtomicInteger();

            // when
            var futures = new java.util.ArrayList<Future<?>>();
            for (int i = 0; i < 40; i++) {
                futures.add(pool.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    if (granted(limiter, "same-key")) {
                        grants.incrementAndGet();
                    }
                    return null;
                }));
            }
            for (Future<?> f : futures) {
                f.get(30, TimeUnit.SECONDS);
            }

            // then
            assertThat(grants.get()).isEqualTo(10);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName(
            "STRESS RAT-08/09: consumption racing the purge of a full bucket never grants more than the capacity for one key")
    void purgeRacingFirstConsumptionNeverDoublesTheQuota() throws Exception {
        // given a limit of one request: a second grant for a key is a second logical bucket
        int rounds = 20_000;
        int callers = 3;
        Bucket4jRateLimiter limiter = limiter(1);
        ExecutorService pool = Executors.newFixedThreadPool(callers + 1);
        try {
            CyclicBarrier roundStart = new CyclicBarrier(callers + 1);
            int[] doubled = {0};
            var futures = new java.util.ArrayList<Future<?>>();
            AtomicInteger[] grants = new AtomicInteger[rounds];
            for (int i = 0; i < rounds; i++) {
                grants[i] = new AtomicInteger();
            }

            // when callers and a purger run every round against a fresh key
            futures.add(pool.submit(() -> {
                for (int r = 0; r < rounds; r++) {
                    roundStart.await(30, TimeUnit.SECONDS);
                    limiter.purge();
                    limiter.purge();
                }
                return null;
            }));
            for (int c = 0; c < callers; c++) {
                futures.add(pool.submit(() -> {
                    for (int r = 0; r < rounds; r++) {
                        roundStart.await(30, TimeUnit.SECONDS);
                        if (granted(limiter, "k" + r)) {
                            grants[r].incrementAndGet();
                        }
                    }
                    return null;
                }));
            }
            for (Future<?> f : futures) {
                f.get(120, TimeUnit.SECONDS);
            }

            // then
            for (AtomicInteger g : grants) {
                if (g.get() > 1) {
                    doubled[0]++;
                }
            }
            assertThat(doubled[0])
                    .as("keys granted more than their capacity of 1 because a purge split the bucket")
                    .isZero();
        } finally {
            pool.shutdownNow();
        }
    }
}
