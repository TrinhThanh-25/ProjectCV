package com.trinhthanh.marketplace.storefront.internal.web.buyer.response;

import com.trinhthanh.marketplace.shared.image.ImageResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.storefront.internal.service.ShopPageView;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A Shop's public page. It carries no Seller, status or Product other than the active count, and no Follower other than their number. */
public record ShopPageResponse(
        UUID id,
        String slug,
        String name,
        @Nullable String description,
        String addressLine,
        @Nullable ImageResponse logo,
        @Nullable ImageResponse banner,
        Instant joinedAt,
        long activeProductCount,
        long followerCount,
        @Nullable BigDecimal rating,
        long reviewCount) {

    public static ShopPageResponse from(ShopPageView shop, ImageUrls imageUrls) {
        return new ShopPageResponse(
                shop.id(),
                shop.slug(),
                shop.name(),
                shop.description(),
                shop.addressLine(),
                imageUrls.ofNullable(shop.logoImageId()),
                imageUrls.ofNullable(shop.bannerImageId()),
                shop.joinedAt(),
                shop.activeProductCount(),
                shop.followerCount(),
                shop.rating(),
                shop.reviewCount());
    }
}
