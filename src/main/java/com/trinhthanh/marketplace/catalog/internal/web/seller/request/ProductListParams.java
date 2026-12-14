package com.trinhthanh.marketplace.catalog.internal.web.seller.request;

import jakarta.validation.constraints.Pattern;

/** The query of {@code GET /api/v1/seller/products}. Only {@code createdAt} sorts. */
public record ProductListParams(
        @Pattern(regexp = "createdAt,(asc|desc)", message = "must be createdAt, then asc or desc")
        String sort) {

    public ProductListParams {
        sort = sort == null ? "createdAt,desc" : sort;
    }
}
