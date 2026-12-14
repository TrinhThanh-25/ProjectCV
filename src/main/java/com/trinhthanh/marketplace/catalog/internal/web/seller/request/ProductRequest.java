package com.trinhthanh.marketplace.catalog.internal.web.seller.request;

import com.trinhthanh.marketplace.catalog.internal.service.ProductDetails;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Create or replace a Product. Text is trimmed as it comes in. A blank description is stored as null, and an omitted
 * {@code imageIds} is empty. Up to 9 Images, none twice.
 */
public record ProductRequest(
        @NotBlank @Size(max = 200) String name,
        @Nullable @Size(max = 5000) String description,
        @NotNull UUID categoryId,
        @Size(max = 9) List<@NotNull UUID> imageIds) {

    public ProductRequest {
        name = name == null ? null : name.strip();
        description = description == null ? null : description.strip();
        imageIds = imageIds == null ? List.of() : List.copyOf(imageIds);
    }

    @AssertTrue(message = "must not repeat an Image") boolean isImageIdsDistinct() {
        return new HashSet<>(imageIds).size() == imageIds.size();
    }

    public ProductDetails details() {
        return new ProductDetails(
                name, description == null || description.isEmpty() ? null : description, categoryId, imageIds);
    }
}
