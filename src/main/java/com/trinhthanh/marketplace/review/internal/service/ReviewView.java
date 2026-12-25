package com.trinhthanh.marketplace.review.internal.service;

import com.trinhthanh.marketplace.review.internal.entity.Review;
import com.trinhthanh.marketplace.review.internal.entity.ReviewImage;
import com.trinhthanh.marketplace.review.internal.entity.ReviewableItem;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A Review with the Order item's option values and the end of its window, for the Buyer who wrote it. */
public record ReviewView(
        UUID id,
        UUID productId,
        int rating,
        @Nullable String comment,
        List<UUID> imageIds,
        String reviewerName,
        @Nullable UUID reviewerAvatarImageId,
        List<String> optionValues,
        Instant createdAt,
        Instant updatedAt,
        Instant windowEndsAt) {

    public ReviewView {
        imageIds = List.copyOf(imageIds);
        optionValues = List.copyOf(optionValues);
    }

    static ReviewView of(Review review, ReviewableItem item) {
        return new ReviewView(
                review.getId(),
                review.getProductId(),
                review.getRating(),
                review.getComment(),
                review.getImages().stream().map(ReviewImage::getImageId).toList(),
                review.getReviewerName(),
                review.getReviewerAvatarImageId(),
                item.getOptionValues(),
                review.getCreatedAt(),
                review.getUpdatedAt(),
                item.getWindowEndsAt());
    }
}
