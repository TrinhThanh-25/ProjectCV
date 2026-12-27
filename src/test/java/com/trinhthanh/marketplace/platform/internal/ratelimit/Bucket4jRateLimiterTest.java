package com.trinhthanh.marketplace.platform.internal.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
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
        limiter.limit("login").take("1.2.3.4");
        limiter.limit("login").take("1.2.3.4");

        // when / then
        assertThatThrownBy(() -> limiter.limit("login").take("1.2.3.4"))
                .isInstanceOfSatisfying(DomainException.class, e -> {
                    assertThat(e.code()).isEqualTo(PlatformErrorCode.RATE_LIMITED);
                    assertThat(Long.parseLong(e.responseHeaders().get("Retry-After")))
                            .isBetween(1L, 3600L);
                });
    }

    @Test
    @DisplayName("Taking a limit that is not configured stops with its name, and a configured one is taken")
    void unknownLimitRefusedNamingIt() {
        // given
        Bucket4jRateLimiter limiter = limiter(1, Duration.ofHours(1));

        // when / then
        assertThat(limiter.limit("login")).isNotNull();
        assertThatThrownBy(() -> limiter.limit("nope"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("nope");
    }

    @Test
    @DisplayName("Each key has its own bucket")
    void keysAreIndependent() {
        // given
        Bucket4jRateLimiter limiter = limiter(1, Duration.ofHours(1));
        limiter.limit("login").take("a");

        // when / then
        limiter.limit("login").take("b");
        assertThatThrownBy(() -> limiter.limit("login").take("a")).isInstanceOf(DomainException.class);
    }

    @Test
    @DisplayName("Buckets that have refilled completely are dropped, and a bucket still in use is kept")
    void purgeKeepsTheMapSmall() {
        // given
        Bucket4jRateLimiter quick = limiter(2, Duration.ofMillis(10));
        quick.limit("login").take("a");
        Bucket4jRateLimiter slow = limiter(1, Duration.ofHours(1));
        slow.limit("login").take("a");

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
