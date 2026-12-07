package com.trinhthanh.marketplace.identity.internal.service.admin;

import com.trinhthanh.marketplace.shared.security.Role;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** One User as the Admin list shows them. {@code status} is the Account status name. */
public record AdminUserView(
        UUID id,
        String email,
        String displayName,
        List<Role> roles,
        String status,
        boolean emailVerified,
        Instant createdAt) {

    public AdminUserView {
        roles = List.copyOf(roles);
    }
}
