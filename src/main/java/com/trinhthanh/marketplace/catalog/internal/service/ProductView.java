package com.trinhthanh.marketplace.catalog.internal.service;

import com.trinhthanh.marketplace.catalog.internal.entity.Product;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A Product as the web layer sees it: no entity leaves the service layer. */
public record ProductView(
        UUID id,
        String name,
        String slug,
        @Nullable String description,
        UUID categoryId,
        String status,
        List<UUID> imageIds,
        List<OptionView> options,
        List<VariantView> variants,
        @Nullable Instant firstPublishedAt,
        Instant createdAt,
        Instant updatedAt) {

    public ProductView {
        imageIds = List.copyOf(imageIds);
        options = List.copyOf(options);
        variants = List.copyOf(variants);
    }

    static ProductView from(Product product, List<OptionView> options, List<VariantView> variants) {
        return new ProductView(
                product.getId(),
                product.getName(),
                product.getSlug(),
                product.getDescription(),
                product.getCategoryId(),
                product.getStatus().name(),
                List.copyOf(product.getImageIds()),
                options,
                variants,
                product.getFirstPublishedAt(),
                product.getCreatedAt(),
                product.getUpdatedAt());
    }
}
