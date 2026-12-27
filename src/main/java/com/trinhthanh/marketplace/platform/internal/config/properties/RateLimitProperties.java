package com.trinhthanh.marketplace.platform.internal.config.properties;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The rate limits (security.md#abuse-protection), by name: {@code marketplace.rate-limit.limits.<name>} holds the
 * number of {@code requests} allowed per {@code per}, for one key such as an IP address or an email. A module asks for
 * a limit by name through {@code RateLimitApi}, and the values here are the only place the numbers live.
 */
@Validated
@ConfigurationProperties("marketplace.rate-limit")
public record RateLimitProperties(@DefaultValue Map<String, Limit> limits) {

    public RateLimitProperties {
        limits = Map.copyOf(limits);
    }

    /** {@code requests} per {@code per}, refilled steadily. */
    public record Limit(@Min(1) int requests, @NotNull Duration per) {}
}
