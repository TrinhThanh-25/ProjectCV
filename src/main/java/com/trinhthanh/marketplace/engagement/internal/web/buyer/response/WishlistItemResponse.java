package com.trinhthanh.marketplace.engagement.internal.web.buyer.response;

import com.trinhthanh.marketplace.engagement.internal.service.UnavailableReason;
import com.trinhthanh.marketplace.engagement.internal.service.WishlistItemView;
import com.trinhthanh.marketplace.shared.image.ImageResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.shared.money.Money;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * One saved Product. It carries no Product or Shop status, no Seller's ID, no SKU and no Stock quantity:
 * {@code purchasable} and {@code unavailableReason} say what is wrong.
 */
public record WishlistItemResponse(
        UUID productId,
        String slug,
        String name,
        @Nullable ImageResponse image,
        @Nullable Money minPrice,
        @Nullable Money maxPrice,
        Shop shop,
        boolean purchasable,
        @Nullable UnavailableReason unavailableReason,
        Instant addedAt) {

    /** The Shop that sells the Product. */
    public record Shop(UUID id, String slug, String name) {}

    public static WishlistItemResponse from(WishlistItemView view, ImageUrls imageUrls) {
        return new WishlistItemResponse(
                view.productId(),
                view.slug(),
                view.name(),
                imageUrls.ofNullable(view.imageId()),
                view.minPrice(),
                view.maxPrice(),
                new Shop(view.shopId(), view.shopSlug(), view.shopName()),
                view.purchasable(),
                view.unavailableReason(),
                view.addedAt());
    }
}
