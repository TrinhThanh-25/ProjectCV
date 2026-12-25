package com.trinhthanh.marketplace.review.internal.web.buyer.response;

import com.trinhthanh.marketplace.review.internal.service.ReviewListItem;
import com.trinhthanh.marketplace.shared.image.ImageResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A Review of a Product, as anyone sees it. It holds no ID of its reviewer, Order or Order item: the reviewer is the name and Avatar they had when they wrote it. */
public record ProductReviewResponse(
        UUID id,
        int rating,
        @Nullable String comment,
        List<ImageResponse> images,
        ReviewResponse.Reviewer reviewer,
        List<String> optionValues,
        Instant createdAt,
        Instant updatedAt) {

    public ProductReviewResponse {
        images = List.copyOf(images);
        optionValues = List.copyOf(optionValues);
    }

    public static ProductReviewResponse from(ReviewListItem item, ImageUrls imageUrls) {
        return new ProductReviewResponse(
                item.id(),
                item.rating(),
                item.comment(),
                item.imageIds().stream().map(imageUrls::of).toList(),
                new ReviewResponse.Reviewer(item.reviewerName(), imageUrls.ofNullable(item.reviewerAvatarImageId())),
                item.optionValues(),
                item.createdAt(),
                item.updatedAt());
    }
}
