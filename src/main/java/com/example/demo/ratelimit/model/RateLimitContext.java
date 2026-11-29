package com.example.demo.ratelimit.model;

import java.util.Objects;
import java.util.Optional;

public record RateLimitContext(
    Optional<String> clientIp,
    Optional<Long> userId,
    Optional<String> endpointId,
    String httpMethod
) {
    public RateLimitContext {
        Objects.requireNonNull(clientIp, "clientIp");
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(endpointId, "endpointId");
        if (clientIp.filter(String::isBlank).isPresent()
            || userId.filter(id -> id <= 0).isPresent()
            || endpointId.filter(String::isBlank).isPresent()
            || httpMethod == null || httpMethod.isBlank()) {
            throw new IllegalArgumentException("Invalid rate-limit request identity");
        }
    }
}
