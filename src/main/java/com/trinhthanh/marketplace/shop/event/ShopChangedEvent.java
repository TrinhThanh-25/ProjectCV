package com.trinhthanh.marketplace.shop.event;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A snapshot of a Shop after a write: every value the storefront shows, in any status. The {@code version} strictly
 * increases with every write to the Shop, so a listener applies a snapshot only if it is newer than the one it holds.
 *
 * @param status the Shop's status name ({@code ACTIVE} or {@code INACTIVE})
 * @param joinedAt when the Shop was created
 */
public record ShopChangedEvent(
        UUID shopId,
        long version,
        String slug,
        String name,
        @Nullable String description,
        String addressLine,
        @Nullable UUID logoImageId,
        @Nullable UUID bannerImageId,
        String status,
        Instant joinedAt) {}
