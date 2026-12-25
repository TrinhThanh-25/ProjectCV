package com.trinhthanh.marketplace.storefront.internal.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A visible Shop as its page shows it. */
public record ShopPageView(
        UUID id,
        String slug,
        String name,
        @Nullable String description,
        String addressLine,
        @Nullable UUID logoImageId,
        @Nullable UUID bannerImageId,
        Instant joinedAt,
        long activeProductCount,
        long followerCount,
        @Nullable BigDecimal rating,
        long reviewCount) {}
