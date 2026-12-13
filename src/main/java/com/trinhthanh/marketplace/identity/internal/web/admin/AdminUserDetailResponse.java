package com.trinhthanh.marketplace.identity.internal.web.admin;

import com.trinhthanh.marketplace.identity.Role;
import com.trinhthanh.marketplace.identity.internal.service.admin.AdminUserDetailView;
import com.trinhthanh.marketplace.identity.internal.service.admin.AdminUserView;
import com.trinhthanh.marketplace.shared.image.ImageResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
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
        @Nullable Instant lastActiveAt,
        @Nullable ImageResponse avatar) {

    /** The Avatar's URLs come from {@code shared}, as in the User's own Profile (ADR-0030). */
    static AdminUserDetailResponse from(AdminUserDetailView view, ImageUrls imageUrls) {
        AdminUserView user = view.user();
        UUID avatarImageId = view.avatarImageId();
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
                view.lastActiveAt(),
                avatarImageId == null ? null : imageUrls.of(avatarImageId));
    }
}
