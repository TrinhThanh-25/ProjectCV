package com.trinhthanh.marketplace.identity.internal.web.buyer.response;

import com.trinhthanh.marketplace.identity.internal.service.session.SessionView;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One entry of the sessions list. No IP address is kept, so none is shown. */
public record SessionResponse(
        UUID id,
        Instant createdAt,
        Instant lastUsedAt,
        @Nullable String userAgent,
        boolean current) {

    public static SessionResponse from(SessionView view) {
        return new SessionResponse(view.id(), view.createdAt(), view.lastUsedAt(), view.userAgent(), view.current());
    }
}
