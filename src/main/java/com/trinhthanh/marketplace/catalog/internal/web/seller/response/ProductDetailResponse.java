package com.trinhthanh.marketplace.catalog.internal.web.seller.response;

import com.trinhthanh.marketplace.catalog.internal.service.ProductView;
import com.trinhthanh.marketplace.shared.image.ImageResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** The Seller's view of a Product, with its Options and Variants. */
public record ProductDetailResponse(
        UUID id,
        String name,
        String slug,
        @Nullable String description,
        UUID categoryId,
        String status,
        List<ImageResponse> images,
        List<OptionResponse> options,
        List<VariantResponse> variants,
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
                view.slug(),
                view.description(),
                view.categoryId(),
                view.status(),
                view.imageIds().stream().map(imageUrls::of).toList(),
                view.options().stream().map(OptionResponse::from).toList(),
                view.variants().stream()
                        .map(v -> VariantResponse.from(v, imageUrls))
                        .toList(),
                view.firstPublishedAt(),
                view.createdAt(),
                view.updatedAt());
    }
}
