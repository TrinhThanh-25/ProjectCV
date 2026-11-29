package com.example.demo.auth.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("security.jwt.refresh")
public record RefreshTokenProperties(
    @DefaultValue("7d") Duration tokenTtl,
    @DefaultValue("30d") Duration sessionTtl,
    @DefaultValue("1d") Duration cleanupRetention
) {
    public RefreshTokenProperties {
        if (tokenTtl == null || tokenTtl.isNegative() || tokenTtl.isZero()
            || sessionTtl == null || sessionTtl.isNegative() || sessionTtl.isZero()
            || cleanupRetention == null || cleanupRetention.isNegative()) {
            throw new IllegalArgumentException("Refresh token durations must be positive; retention may be zero");
        }
    }
}
