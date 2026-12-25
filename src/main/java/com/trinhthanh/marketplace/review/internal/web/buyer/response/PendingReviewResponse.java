package com.trinhthanh.marketplace.review.internal.web.buyer.response;

import com.trinhthanh.marketplace.review.internal.service.PendingReviewView;
import com.trinhthanh.marketplace.shared.image.ImageResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One Order item the caller can still review. {@code windowEndsAt} is when it stops being reviewable. */
public record PendingReviewResponse(
        UUID orderItemId,
        UUID orderId,
        UUID productId,
        String productName,
        List<String> optionValues,
        @Nullable ImageResponse image,
        Instant completedAt,
        Instant windowEndsAt) {

    public PendingReviewResponse {
        optionValues = List.copyOf(optionValues);
    }

    public static PendingReviewResponse from(PendingReviewView view, ImageUrls imageUrls) {
        return new PendingReviewResponse(
                view.orderItemId(),
                view.orderId(),
                view.productId(),
                view.productName(),
                view.optionValues(),
                imageUrls.ofNullable(view.imageId()),
                view.completedAt(),
                view.windowEndsAt());
    }
}
