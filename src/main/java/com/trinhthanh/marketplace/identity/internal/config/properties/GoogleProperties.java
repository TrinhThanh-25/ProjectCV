package com.trinhthanh.marketplace.identity.internal.config.properties;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Google sign-in (ADR-0028). {@code clientIds} is the allowlist of our Google client IDs, one per app (web, Android,
 * iOS); an ID token is accepted only for one of them, and an empty list refuses every token. There is no client secret.
 * {@code jwksUri} is where Google publishes its signing keys, fetched with the given connect and read timeouts.
 */
@ConfigurationProperties("marketplace.google")
public record GoogleProperties(
        @DefaultValue List<String> clientIds,

        @DefaultValue("https://www.googleapis.com/oauth2/v3/certs")
        String jwksUri,

        @DefaultValue("PT2S") Duration connectTimeout,
        @DefaultValue("PT5S") Duration readTimeout) {

    public GoogleProperties {
        List<String> cleaned = clientIds.stream()
                .map(String::strip)
                .filter(id -> !id.isEmpty())
                .toList();
        clientIds = List.copyOf(cleaned);
    }
}
