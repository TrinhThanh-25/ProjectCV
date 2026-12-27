package com.trinhthanh.marketplace.engagement.internal.service;

import com.trinhthanh.marketplace.shared.money.Money;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One saved Product with its current details. {@code unavailableReason} is null while it can be bought. */
public record WishlistItemView(
        UUID productId,
        String slug,
        String name,
        @Nullable UUID imageId,
        @Nullable Money minPrice,
        @Nullable Money maxPrice,
        UUID shopId,
        String shopSlug,
        String shopName,
        boolean purchasable,
        @Nullable UnavailableReason unavailableReason,
        Instant addedAt) {}
