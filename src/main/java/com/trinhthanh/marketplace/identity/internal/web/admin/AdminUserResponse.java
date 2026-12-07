package com.trinhthanh.marketplace.identity.internal.web.admin;

import com.trinhthanh.marketplace.identity.internal.service.admin.AdminUserView;
import com.trinhthanh.marketplace.shared.security.Role;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** One row of the Admin user list. */
record AdminUserResponse(
        UUID id,
        String email,
        String displayName,
        List<Role> roles,
        String status,
        boolean emailVerified,
        Instant createdAt) {

    static AdminUserResponse from(AdminUserView view) {
        return new AdminUserResponse(
                view.id(),
                view.email(),
                view.displayName(),
                view.roles(),
                view.status(),
                view.emailVerified(),
                view.createdAt());
    }
}
