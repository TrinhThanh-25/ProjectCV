package com.trinhthanh.marketplace.engagement.internal.repository;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One row of the followed-Shops query: the Follow and the Shop's name, Slug and logo. */
public interface FollowedShopRow {

    UUID getShopId();

    String getSlug();

    String getName();

    @Nullable UUID getLogoImageId();

    Instant getFollowedAt();
}
