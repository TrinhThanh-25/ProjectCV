package com.trinhthanh.marketplace.shop.internal.service;

import com.trinhthanh.marketplace.shop.internal.entity.Shop;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A Shop as the web layer sees it: no entity leaves the service layer. */
public record ShopView(
        UUID id,
        UUID ownerId,
        String name,
        String slug,
        @Nullable String description,
        String addressLine,
        @Nullable UUID logoImageId,
        @Nullable UUID bannerImageId,
        String status,
        Instant createdAt) {

    static ShopView from(Shop shop) {
        return new ShopView(
                shop.getId(),
                shop.getOwnerId(),
                shop.getName(),
                shop.getSlug(),
                shop.getDescription(),
                shop.getAddressLine(),
                shop.getLogoImageId(),
                shop.getBannerImageId(),
                shop.getStatus().name(),
                shop.getCreatedAt());
    }
}
