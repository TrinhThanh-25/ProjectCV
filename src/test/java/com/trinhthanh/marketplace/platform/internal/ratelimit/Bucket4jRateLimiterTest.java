package com.trinhthanh.marketplace.platform.internal.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import com.trinhthanh.marketplace.platform.exception.PlatformErrorCode;
import com.trinhthanh.marketplace.platform.internal.config.properties.RateLimitProperties;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class Bucket4jRateLimiterTest {

    private static Bucket4jRateLimiter limiter(int requests, Duration per) {
        return new Bucket4jRateLimiter(
                new RateLimitProperties(Map.of("login", new RateLimitProperties.Limit(requests, per))));
    }

    @Test
    @DisplayName("The request over the limit is RATE_LIMITED with a Retry-After of at least a second")
    void refusesOverTheLimit() {
        // given
        Bucket4jRateLimiter limiter = limiter(2, Duration.ofHours(1));
        limiter.check("login", "1.2.3.4");
        limiter.check("login", "1.2.3.4");

        // when / then
        assertThatThrownBy(() -> limiter.check("login", "1.2.3.4")).isInstanceOfSatisfying(DomainException.class, e -> {
            assertThat(e.code()).isEqualTo(PlatformErrorCode.RATE_LIMITED);
            assertThat(Long.parseLong(e.responseHeaders().get("Retry-After"))).isBetween(1L, 3600L);
        });
    }

    @Test
    @DisplayName("requireConfigured passes for configured names and names every missing one otherwise")
    void requireConfiguredRefusesAnUnknownName() {
        Bucket4jRateLimiter limiter = limiter(1, Duration.ofHours(1));
        limiter.requireConfigured(java.util.List.of("login"));
        assertThatThrownBy(() -> limiter.requireConfigured(java.util.List.of("login", "nope", "gone")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("nope")
                .hasMessageContaining("gone");
    }

    @Test
    @DisplayName("Each key has its own bucket")
    void keysAreIndependent() {
        // given
        Bucket4jRateLimiter limiter = limiter(1, Duration.ofHours(1));
        limiter.check("login", "a");

        // when / then
        limiter.check("login", "b");
        assertThatThrownBy(() -> limiter.check("login", "a")).isInstanceOf(DomainException.class);
    }

    @Test
    @DisplayName("Asking for a limit that is not configured is a bug, not a rate limit")
    void unknownLimit() {
        // when / then
        assertThatIllegalArgumentException()
                .isThrownBy(() -> limiter(1, Duration.ofHours(1)).check("nope", "a"));
    }

    @Test
    @DisplayName("Buckets that have refilled completely are dropped, and a bucket still in use is kept")
    void purgeKeepsTheMapSmall() {
        // given
        Bucket4jRateLimiter quick = limiter(2, Duration.ofMillis(10));
        quick.check("login", "a");
        Bucket4jRateLimiter slow = limiter(1, Duration.ofHours(1));
        slow.check("login", "a");

        // when
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            quick.purge();
            assertThat(quick.size()).isZero();
        });
        slow.purge();

        // then
        assertThat(slow.size()).isEqualTo(1);
    }
}
