package com.trinhthanh.marketplace.user.internal.web.buyer;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One entry of the sessions list. No IP address is kept, so none is shown. */
public record SessionResponse(
        UUID id,
        Instant createdAt,
        Instant lastUsedAt,
        @Nullable String userAgent,
        boolean current) {}
