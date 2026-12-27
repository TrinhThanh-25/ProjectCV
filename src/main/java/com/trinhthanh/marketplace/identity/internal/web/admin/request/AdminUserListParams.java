package com.trinhthanh.marketplace.identity.internal.web.admin.request;

import com.trinhthanh.marketplace.identity.api.Role;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * The query of {@code GET /api/v1/admin/users}. {@code q} is trimmed as it comes in, so its length is checked in the
 * form that is searched. A value that does not bind (an unknown role, a text for a boolean) is a validation error too.
 */
public record AdminUserListParams(
        @Size(min = 1, max = 100) @Nullable String q,
        @Nullable Role role,

        @Pattern(regexp = "ACTIVE|SUSPENDED", message = "must be ACTIVE or SUSPENDED") @Nullable String status,

        @Nullable Boolean emailVerified,

        @Pattern(
                regexp = "createdAt,(asc|desc)|email,(asc|desc)",
                message = "must be createdAt or email, then asc or desc")
        String sort) {

    public AdminUserListParams {
        q = q == null ? null : q.strip();
        sort = sort == null ? "createdAt,desc" : sort;
    }
}
