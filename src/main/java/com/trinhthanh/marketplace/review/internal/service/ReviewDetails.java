package com.trinhthanh.marketplace.review.internal.service;

import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** What a Buyer writes in a Review, already trimmed and range-checked by the web layer. */
public record ReviewDetails(int rating, @Nullable String comment, List<UUID> imageIds) {

    public ReviewDetails {
        imageIds = List.copyOf(imageIds);
    }
}
