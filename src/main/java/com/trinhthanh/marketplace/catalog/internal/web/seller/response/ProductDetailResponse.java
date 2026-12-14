package com.trinhthanh.marketplace.catalog.internal.web.seller.response;

import com.trinhthanh.marketplace.catalog.internal.service.ProductView;
import com.trinhthanh.marketplace.shared.image.ImageResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** The Seller's view of a Product. {@code options} and {@code variants} stay empty until they can be added. */
public record ProductDetailResponse(
        UUID id,
        String name,
        @Nullable String description,
        UUID categoryId,
        String status,
        List<ImageResponse> images,
        List<Object> options,
        List<Object> variants,
        @Nullable Instant firstPublishedAt,
        Instant createdAt,
        Instant updatedAt) {

    public ProductDetailResponse {
        images = List.copyOf(images);
        options = List.copyOf(options);
        variants = List.copyOf(variants);
    }

    public static ProductDetailResponse from(ProductView view, ImageUrls imageUrls) {
        return new ProductDetailResponse(
                view.id(),
                view.name(),
                view.description(),
                view.categoryId(),
                view.status(),
                view.imageIds().stream().map(imageUrls::of).toList(),
                List.of(),
                List.of(),
                view.firstPublishedAt(),
                view.createdAt(),
                view.updatedAt());
    }
}
