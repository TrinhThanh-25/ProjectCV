package com.trinhthanh.marketplace.shop.internal.service;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** The fields a Seller gives for their Shop, already trimmed and validated. */
public record ShopDetails(
        String name,
        @Nullable String description,
        String addressLine,
        @Nullable UUID logoImageId,
        @Nullable UUID bannerImageId) {}
