package com.trinhthanh.marketplace.storefront.internal.service;

import com.trinhthanh.marketplace.shared.money.Money;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A visible Product as the list shows it. */
public record ProductCardView(
        String slug,
        String name,
        @Nullable UUID imageId,
        Money minPrice,
        Money maxPrice,
        boolean inStock,
        String shopSlug,
        String shopName) {}
