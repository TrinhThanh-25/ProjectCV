package com.trinhthanh.marketplace.catalog.internal.service;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One row of the Seller's Product list. {@code variantCount} is how many Variants the Product has. */
public record ProductSummary(
        UUID id,
        String name,
        String slug,
        String status,
        @Nullable UUID imageId,
        int variantCount,
        Instant createdAt,
        @Nullable Instant firstPublishedAt) {}
