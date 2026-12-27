package com.trinhthanh.marketplace.identity.internal.service;

import com.trinhthanh.marketplace.identity.api.Role;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** The caller's User as {@code GET /api/v1/me} shows it. {@code pendingEmail} is filled from the Email change ticket. */
public record UserView(
        UUID id,
        String email,
        boolean emailVerified,
        @Nullable String pendingEmail,
        List<Role> roles,
        Instant createdAt) {

    public UserView {
        roles = List.copyOf(roles);
    }
}
