package com.trinhthanh.marketplace.shop.internal.web.admin.response;

import com.trinhthanh.marketplace.shared.image.ImageResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.shop.internal.service.ShopView;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** The Admin's view of a Shop: the Seller's view plus the owner's User ID, and no email. */
public record AdminShopDetailResponse(
        UUID id,
        UUID ownerId,
        String name,
        String slug,
        @Nullable String description,
        String addressLine,
        @Nullable ImageResponse logo,
        @Nullable ImageResponse banner,
        String status,
        Instant createdAt) {

    public static AdminShopDetailResponse from(ShopView view, ImageUrls imageUrls) {
        return new AdminShopDetailResponse(
                view.id(),
                view.ownerId(),
                view.name(),
                view.slug(),
                view.description(),
                view.addressLine(),
                imageUrls.ofNullable(view.logoImageId()),
                imageUrls.ofNullable(view.bannerImageId()),
                view.status(),
                view.createdAt());
    }
}
