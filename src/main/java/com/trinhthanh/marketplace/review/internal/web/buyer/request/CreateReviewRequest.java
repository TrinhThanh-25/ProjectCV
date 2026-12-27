package com.trinhthanh.marketplace.review.internal.web.buyer.request;

import com.trinhthanh.marketplace.review.internal.service.ReviewDetails;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Write a Review. The comment is trimmed as it comes in, so its limit counts the trimmed text, and a blank one is stored
 * as none.
 */
public record CreateReviewRequest(
        @NotNull UUID orderItemId,
        @NotNull @Min(1) @Max(5) Integer rating,
        @Nullable @Size(max = 2000) String comment,
        @Nullable @Size(max = 10) List<@NotNull UUID> imageIds) {

    public CreateReviewRequest {
        comment = comment == null ? null : comment.strip();
        imageIds = imageIds == null ? null : Collections.unmodifiableList(new ArrayList<>(imageIds));
    }

    public ReviewDetails details() {
        return new ReviewDetails(
                rating, comment == null || comment.isEmpty() ? null : comment, imageIds == null ? List.of() : imageIds);
    }
}
