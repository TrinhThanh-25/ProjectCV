package com.trinhthanh.marketplace.platform.internal.ratelimit;

import com.trinhthanh.marketplace.platform.api.RateLimitApi;
import com.trinhthanh.marketplace.platform.exception.PlatformErrorCode;
import com.trinhthanh.marketplace.platform.internal.config.properties.RateLimitProperties;
import com.trinhthanh.marketplace.shared.error.DomainException;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Component;

/**
 * Bucket4j buckets in memory, one per limit and key (security.md#abuse-protection). They live on one instance only,
 * which is the deployment (ADR-0010). A bucket that has refilled completely is the same as a new one, so those are
 * dropped every so often and the map never grows with the keys an attacker invents.
 */
@Component
public final class Bucket4jRateLimiter implements RateLimitApi {

    private static final int PURGE_EVERY = 1024;
    private static final long NANOS_PER_SECOND = Duration.ofSeconds(1).toNanos();

    private record Entry(Bucket bucket, long capacity) {}

    private final Map<String, RateLimitProperties.Limit> limits;
    private final ConcurrentMap<String, Entry> buckets = new ConcurrentHashMap<>();
    private final AtomicInteger calls = new AtomicInteger();

    public Bucket4jRateLimiter(RateLimitProperties properties) {
        this.limits = properties.limits();
    }

    @Override
    public void check(String limit, String key) {
        RateLimitProperties.Limit configured = limits.get(limit);
        if (configured == null) {
            throw new IllegalArgumentException("No rate limit is configured as '" + limit + "'");
        }
        if (calls.incrementAndGet() % PURGE_EVERY == 0) {
            purge();
        }
        // Consuming inside compute makes it atomic with purge's computeIfPresent on the same key, so a purge
        // cannot drop the bucket between the lookup and the consumption and split the quota.
        ConsumptionProbe[] result = new ConsumptionProbe[1];
        buckets.compute(limit + '|' + key, (ignored, existing) -> {
            Entry entry = existing != null ? existing : newEntry(configured);
            result[0] = entry.bucket().tryConsumeAndReturnRemaining(1);
            return entry;
        });
        ConsumptionProbe probe = result[0];
        if (!probe.isConsumed()) {
            long seconds = Math.max(1, Math.ceilDiv(probe.getNanosToWaitForRefill(), NANOS_PER_SECOND));
            throw new DomainException(PlatformErrorCode.RATE_LIMITED, Map.of("Retry-After", Long.toString(seconds)));
        }
    }

    @Override
    public void requireConfigured(java.util.Collection<String> names) {
        List<String> missing =
                names.stream().filter(n -> !limits.containsKey(n)).toList();
        if (!missing.isEmpty()) {
            throw new IllegalStateException("No rate limit is configured as " + missing);
        }
    }

    /** Drops the buckets that are full again. Public to the package so a test can run it. */
    void purge() {
        for (String key : buckets.keySet()) {
            buckets.computeIfPresent(
                    key, (ignored, entry) -> entry.bucket().getAvailableTokens() >= entry.capacity() ? null : entry);
        }
    }

    int size() {
        return buckets.size();
    }

    private static Entry newEntry(RateLimitProperties.Limit limit) {
        Bucket bucket = Bucket.builder()
                .addLimit(Bandwidth.builder()
                        .capacity(limit.requests())
                        .refillGreedy(limit.requests(), limit.per())
                        .build())
                .build();
        return new Entry(bucket, limit.requests());
    }
}
