package com.trinhthanh.marketplace.platform.internal.config.properties;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** The strict CORS allowlist of frontend origins (security.md#transport-and-exposure). Local origin only for now. */
@ConfigurationProperties("marketplace.cors")
public record CorsProperties(
        @DefaultValue("http://localhost:3000") List<String> allowedOrigins) {

    public CorsProperties {
        allowedOrigins = List.copyOf(allowedOrigins);
    }
}
