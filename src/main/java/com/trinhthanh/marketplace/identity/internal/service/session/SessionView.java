package com.trinhthanh.marketplace.identity.internal.service.session;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One active Session as the sessions list shows it. {@code current} is true for the caller's own Session. */
public record SessionView(
        UUID id,
        Instant createdAt,
        Instant lastUsedAt,
        @Nullable String userAgent,
        boolean current) {}
