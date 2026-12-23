package com.trinhthanh.marketplace.catalog.internal.web.seller.response;

import com.trinhthanh.marketplace.catalog.internal.service.ProductSummary;
import com.trinhthanh.marketplace.shared.image.ImageResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One row of the Seller's Product list. {@code image} is the first Image, null while there is none. */
public record ProductSummaryResponse(
        UUID id,
        String name,
        String slug,
        String status,
        @Nullable ImageResponse image,
        int variantCount,
        Instant createdAt,
        @Nullable Instant firstPublishedAt) {

    public static ProductSummaryResponse from(ProductSummary summary, ImageUrls imageUrls) {
        return new ProductSummaryResponse(
                summary.id(),
                summary.name(),
                summary.slug(),
                summary.status(),
                imageUrls.ofNullable(summary.imageId()),
                summary.variantCount(),
                summary.createdAt(),
                summary.firstPublishedAt());
    }
}
