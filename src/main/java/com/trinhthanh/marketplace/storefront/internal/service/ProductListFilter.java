package com.trinhthanh.marketplace.storefront.internal.service;

import java.math.BigDecimal;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** What the Product list is narrowed to; a {@code null} field does not narrow. */
public record ProductListFilter(
        @Nullable UUID category,
        @Nullable BigDecimal minPrice,
        @Nullable BigDecimal maxPrice,
        @Nullable String shopSlug,
        boolean inStockOnly,
        ProductSort sort) {}
