package com.trinhthanh.marketplace.review.internal.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A Review in a list, with what the Order item it reviews adds: the Product's name, Variant options and Image, and the window end. */
public record ReviewListItem(
        UUID id,
        UUID productId,
        int rating,
        @Nullable String comment,
        List<UUID> imageIds,
        String reviewerName,
        @Nullable UUID reviewerAvatarImageId,
        String productName,
        List<String> optionValues,
        @Nullable UUID productImageId,
        Instant createdAt,
        Instant updatedAt,
        Instant windowEndsAt) {

    public ReviewListItem {
        imageIds = List.copyOf(imageIds);
        optionValues = List.copyOf(optionValues);
    }
}
