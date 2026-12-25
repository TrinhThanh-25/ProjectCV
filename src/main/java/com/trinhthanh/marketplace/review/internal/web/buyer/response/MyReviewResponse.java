package com.trinhthanh.marketplace.review.internal.web.buyer.response;

import com.trinhthanh.marketplace.review.internal.service.ReviewListItem;
import com.trinhthanh.marketplace.shared.image.ImageResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One of the caller's Reviews, with the Product bought. {@code windowEndsAt} is when it stops being editable. */
public record MyReviewResponse(
        UUID id,
        int rating,
        @Nullable String comment,
        List<ImageResponse> images,
        Instant createdAt,
        Instant updatedAt,
        Instant windowEndsAt,
        Product product) {

    public MyReviewResponse {
        images = List.copyOf(images);
    }

    /** The Product bought, as it was named and pictured when the Order was completed. */
    public record Product(
            UUID id,
            String name,
            List<String> optionValues,
            @Nullable ImageResponse image) {

        public Product {
            optionValues = List.copyOf(optionValues);
        }
    }

    public static MyReviewResponse from(ReviewListItem item, ImageUrls imageUrls) {
        return new MyReviewResponse(
                item.id(),
                item.rating(),
                item.comment(),
                item.imageIds().stream().map(imageUrls::of).toList(),
                item.createdAt(),
                item.updatedAt(),
                item.windowEndsAt(),
                new Product(
                        item.productId(),
                        item.productName(),
                        item.optionValues(),
                        imageUrls.ofNullable(item.productImageId())));
    }
}
