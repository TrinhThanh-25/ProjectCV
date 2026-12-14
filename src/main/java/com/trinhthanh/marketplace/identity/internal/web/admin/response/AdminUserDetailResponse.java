package com.trinhthanh.marketplace.identity.internal.web.admin.response;

import com.trinhthanh.marketplace.identity.api.Role;
import com.trinhthanh.marketplace.identity.internal.service.admin.AdminUserDetailView;
import com.trinhthanh.marketplace.identity.internal.service.admin.AdminUserView;
import com.trinhthanh.marketplace.shared.image.ImageResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One User for an Admin: the list row's fields, then the Suspension, the Login lockout and the last activity. */
public record AdminUserDetailResponse(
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

    public AdminUserDetailResponse {
        roles = List.copyOf(roles);
    }

    /** The Avatar's URLs come from {@code shared}, as in the User's own Profile (ADR-0030). */
    public static AdminUserDetailResponse from(AdminUserDetailView view, ImageUrls imageUrls) {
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
                view.lastActiveAt(),
                imageUrls.ofNullable(view.avatarImageId()));
    }
}
