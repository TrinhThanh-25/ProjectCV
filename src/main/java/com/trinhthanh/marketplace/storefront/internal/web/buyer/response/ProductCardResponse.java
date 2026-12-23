package com.trinhthanh.marketplace.storefront.internal.web.buyer.response;

import com.trinhthanh.marketplace.shared.image.ImageResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.shared.money.Money;
import com.trinhthanh.marketplace.storefront.internal.service.ProductCardView;
import org.jspecify.annotations.Nullable;

/** A Product as the public list shows it. */
public record ProductCardResponse(
        String slug,
        String name,
        @Nullable ImageResponse image,
        Money minPrice,
        Money maxPrice,
        boolean inStock,
        ShopRef shop) {

    /** The Shop a card belongs to. */
    public record ShopRef(String slug, String name) {}

    public static ProductCardResponse from(ProductCardView card, ImageUrls imageUrls) {
        return new ProductCardResponse(
                card.slug(),
                card.name(),
                imageUrls.ofNullable(card.imageId()),
                card.minPrice(),
                card.maxPrice(),
                card.inStock(),
                new ShopRef(card.shopSlug(), card.shopName()));
    }
}
