package com.trinhthanh.marketplace.storefront.internal.service;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A visible Shop as its page shows it. */
public record ShopPageView(
        String slug,
        String name,
        @Nullable String description,
        String addressLine,
        @Nullable UUID logoImageId,
        @Nullable UUID bannerImageId,
        Instant joinedAt,
        long activeProductCount) {}
