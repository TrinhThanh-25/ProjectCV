package com.trinhthanh.marketplace.identity.internal.service.admin;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * One User as the Admin detail shows them: the list row plus any Login lockout active now, and the
 * latest time one of their stored Sessions was used.
 */
public record AdminUserDetailView(
        AdminUserView user,
        @Nullable Instant loginLockedUntil,
        @Nullable Instant lastActiveAt,
        @Nullable UUID avatarImageId) {}
