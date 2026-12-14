package com.trinhthanh.marketplace.shop.internal.web.seller.response;

import com.trinhthanh.marketplace.shared.image.ImageResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.shop.internal.service.ShopView;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** The Seller's view of their Shop. {@code logo} and {@code banner} are null while there is none. */
public record ShopResponse(
        UUID id,
        String name,
        String slug,
        @Nullable String description,
        String addressLine,
        @Nullable ImageResponse logo,
        @Nullable ImageResponse banner,
        String status,
        Instant createdAt) {

    public static ShopResponse from(ShopView view, ImageUrls imageUrls) {
        return new ShopResponse(
                view.id(),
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
