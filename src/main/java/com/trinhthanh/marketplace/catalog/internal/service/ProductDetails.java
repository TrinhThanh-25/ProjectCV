package com.trinhthanh.marketplace.catalog.internal.service;

import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** What a Seller sets on a Product: the fields {@code POST} and {@code PUT} both carry. */
public record ProductDetails(String name, @Nullable String description, UUID categoryId, List<UUID> imageIds) {

    public ProductDetails {
        imageIds = List.copyOf(imageIds);
    }
}
