package com.trinhthanh.marketplace.storefront.internal.web.buyer.response;

import com.trinhthanh.marketplace.shared.image.ImageResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.shared.money.Money;
import com.trinhthanh.marketplace.storefront.internal.service.ProductCardView;
import java.math.BigDecimal;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A Product as the public list shows it. */
public record ProductCardResponse(
        UUID id,
        String slug,
        String name,
        @Nullable ImageResponse image,
        Money minPrice,
        Money maxPrice,
        boolean inStock,
        ShopRef shop,
        @Nullable BigDecimal rating,
        long reviewCount) {

    /** The Shop a card belongs to. */
    public record ShopRef(UUID id, String slug, String name) {}

    public static ProductCardResponse from(ProductCardView card, ImageUrls imageUrls) {
        return new ProductCardResponse(
                card.id(),
                card.slug(),
                card.name(),
                imageUrls.ofNullable(card.imageId()),
                card.minPrice(),
                card.maxPrice(),
                card.inStock(),
                new ShopRef(card.shopId(), card.shopSlug(), card.shopName()),
                card.rating(),
                card.reviewCount());
    }
}
