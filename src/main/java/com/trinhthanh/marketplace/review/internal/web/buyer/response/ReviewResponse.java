package com.trinhthanh.marketplace.review.internal.web.buyer.response;

import com.trinhthanh.marketplace.review.internal.service.ReviewView;
import com.trinhthanh.marketplace.shared.image.ImageResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** The caller's Review. {@code windowEndsAt} is when it stops being editable. */
public record ReviewResponse(
        UUID id,
        UUID productId,
        int rating,
        @Nullable String comment,
        List<ImageResponse> images,
        Reviewer reviewer,
        List<String> optionValues,
        Instant createdAt,
        Instant updatedAt,
        Instant windowEndsAt) {

    public ReviewResponse {
        images = List.copyOf(images);
        optionValues = List.copyOf(optionValues);
    }

    /** The reviewer as they were when the Review was written. {@code avatar} is null for none. */
    public record Reviewer(String displayName, @Nullable ImageResponse avatar) {}

    public static ReviewResponse from(ReviewView view, ImageUrls imageUrls) {
        return new ReviewResponse(
                view.id(),
                view.productId(),
                view.rating(),
                view.comment(),
                view.imageIds().stream().map(imageUrls::of).toList(),
                new Reviewer(view.reviewerName(), imageUrls.ofNullable(view.reviewerAvatarImageId())),
                view.optionValues(),
                view.createdAt(),
                view.updatedAt(),
                view.windowEndsAt());
    }
}
