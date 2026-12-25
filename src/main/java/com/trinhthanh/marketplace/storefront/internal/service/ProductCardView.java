package com.trinhthanh.marketplace.storefront.internal.service;

import com.trinhthanh.marketplace.shared.money.Money;
import java.math.BigDecimal;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A visible Product as the list shows it. */
public record ProductCardView(
        UUID id,
        String slug,
        String name,
        @Nullable UUID imageId,
        Money minPrice,
        Money maxPrice,
        boolean inStock,
        UUID shopId,
        String shopSlug,
        String shopName,
        @Nullable BigDecimal rating,
        long reviewCount) {}
