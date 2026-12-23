package com.trinhthanh.marketplace.catalog.api;

import com.trinhthanh.marketplace.shared.money.Money;
import com.trinhthanh.marketplace.shop.id.ShopId;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A Product as the Wishlist shows it.
 *
 * @param active whether the Product is {@code ACTIVE}
 * @param imageId the Product's first Image, or null
 * @param minPrice the lowest Variant price, or null when the Product has no Variant
 * @param maxPrice the highest Variant price, or null when the Product has no Variant
 */
public record WishlistProduct(
        UUID productId,
        ShopId shopId,
        String name,
        String slug,
        boolean active,
        @Nullable UUID imageId,
        @Nullable Money minPrice,
        @Nullable Money maxPrice,
        List<UUID> variantIds) {

    public WishlistProduct {
        variantIds = List.copyOf(variantIds);
    }
}
