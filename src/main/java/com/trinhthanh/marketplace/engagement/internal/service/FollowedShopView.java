package com.trinhthanh.marketplace.engagement.internal.service;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One followed Shop as the Buyer's list shows it. */
public record FollowedShopView(
        UUID shopId, String slug, String name, @Nullable UUID logoImageId, Instant followedAt) {}
