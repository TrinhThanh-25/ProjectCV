package com.trinhthanh.marketplace.identity.internal.web.buyer;

import com.trinhthanh.marketplace.identity.Role;
import com.trinhthanh.marketplace.identity.internal.service.UserView;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** The caller's User: who is signed in and what they can do. {@code pendingEmail} is null when there is none. */
public record MeResponse(
        UUID id,
        String email,
        boolean emailVerified,
        @Nullable String pendingEmail,
        List<Role> roles,
        Instant createdAt) {

    public MeResponse {
        roles = List.copyOf(roles);
    }

    static MeResponse from(UserView view) {
        return new MeResponse(
                view.id(), view.email(), view.emailVerified(), view.pendingEmail(), view.roles(), view.createdAt());
    }
}
