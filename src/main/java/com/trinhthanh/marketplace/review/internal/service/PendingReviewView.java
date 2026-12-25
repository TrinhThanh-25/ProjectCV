package com.trinhthanh.marketplace.review.internal.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One Pending review: an Order item the Buyer can still review. */
public record PendingReviewView(
        UUID orderItemId,
        UUID orderId,
        UUID productId,
        String productName,
        List<String> optionValues,
        @Nullable UUID imageId,
        Instant completedAt,
        Instant windowEndsAt) {

    public PendingReviewView {
        optionValues = List.copyOf(optionValues);
    }
}
