package com.trinhthanh.marketplace.identity.internal.web.admin.response;

import com.trinhthanh.marketplace.identity.api.Role;
import com.trinhthanh.marketplace.identity.internal.service.admin.AdminUserView;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** One row of the Admin user list. */
public record AdminUserResponse(
        UUID id,
        String email,
        String displayName,
        List<Role> roles,
        String status,
        boolean emailVerified,
        Instant createdAt) {

    public AdminUserResponse {
        roles = List.copyOf(roles);
    }

    public static AdminUserResponse from(AdminUserView view) {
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
