package com.trinhthanh.marketplace.shop.internal.web.admin.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/** The query of {@code GET /api/v1/admin/shops}. {@code name} is trimmed as it comes in; only createdAt sorts. */
public record AdminShopListParams(
        @Size(min = 1, max = 100) @Nullable String name,

        @Pattern(regexp = "ACTIVE|INACTIVE", message = "must be ACTIVE or INACTIVE") @Nullable String status,

        @Pattern(regexp = "createdAt,(asc|desc)", message = "must be createdAt, then asc or desc")
        String sort) {

    public AdminShopListParams {
        name = name == null ? null : name.strip();
        sort = sort == null ? "createdAt,desc" : sort;
    }
}
