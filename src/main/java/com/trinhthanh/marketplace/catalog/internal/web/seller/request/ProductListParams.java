package com.trinhthanh.marketplace.catalog.internal.web.seller.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/** The query of {@code GET /api/v1/seller/products}. Only {@code createdAt} sorts. */
public record ProductListParams(
        @Pattern(regexp = "createdAt,(asc|desc)", message = "must be createdAt, then asc or desc")
        String sort,

        @Pattern(regexp = "ACTIVE|HIDDEN|ARCHIVED", message = "must be ACTIVE, HIDDEN or ARCHIVED") @Nullable String status,

        @Size(min = 1, max = 200, message = "must be 1 to 200 characters") @Nullable String name) {

    public ProductListParams {
        sort = sort == null ? "createdAt,desc" : sort;
        name = name == null ? null : name.strip();
    }
}
