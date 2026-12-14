package com.trinhthanh.marketplace.shop.internal.web.seller.request;

import com.trinhthanh.marketplace.shop.internal.service.ShopDetails;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Create a Shop. Text is trimmed as it comes in. The description's blank value is stored as null.
 * The address line takes 12 to 255 characters, like an Address.
 */
public record ShopRequest(
        @NotBlank @Size(max = 100) String name,
        @Nullable @Size(max = 2000) String description,
        @NotNull @Size(min = 12, max = 255) String addressLine,
        @Nullable UUID logoImageId,
        @Nullable UUID bannerImageId) {

    public ShopRequest {
        name = name == null ? null : name.strip();
        description = description == null ? null : description.strip();
        addressLine = addressLine == null ? null : addressLine.strip();
    }

    public ShopDetails details() {
        return new ShopDetails(
                name,
                description == null || description.isEmpty() ? null : description,
                addressLine,
                logoImageId,
                bannerImageId);
    }
}
