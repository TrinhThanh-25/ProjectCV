package com.trinhthanh.marketplace.identity.internal.web.admin;

import com.trinhthanh.marketplace.identity.internal.service.admin.AdminUserDetailView;
import com.trinhthanh.marketplace.identity.internal.service.admin.AdminUserView;
import com.trinhthanh.marketplace.shared.security.Role;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One User for an Admin: the list row's fields, then the Suspension, the Login lockout and the last activity. */
record AdminUserDetailResponse(
        UUID id,
        String email,
        String displayName,
        List<Role> roles,
        String status,
        boolean emailVerified,
        Instant createdAt,
        @Nullable Instant suspendedAt,
        @Nullable String suspensionReason,
        @Nullable Instant loginLockedUntil,
        @Nullable Instant lastActiveAt) {

    static AdminUserDetailResponse from(AdminUserDetailView view) {
        AdminUserView user = view.user();
        return new AdminUserDetailResponse(
                user.id(),
                user.email(),
                user.displayName(),
                user.roles(),
                user.status(),
                user.emailVerified(),
                user.createdAt(),
                view.suspendedAt(),
                view.suspensionReason(),
                view.loginLockedUntil(),
                view.lastActiveAt());
    }
}
