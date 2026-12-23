package com.trinhthanh.marketplace.catalog.api;

import com.trinhthanh.marketplace.shared.money.Money;
import com.trinhthanh.marketplace.shop.id.ShopId;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A Variant as the Cart shows it.
 *
 * @param optionValues the labels of its Option values, ordered by Option position
 * @param imageId the Variant's own Image, else the Product's first, else null
 */
public record CartVariant(
        UUID variantId,
        UUID productId,
        ShopId shopId,
        String productName,
        String productSlug,
        boolean productActive,
        Money price,
        List<String> optionValues,
        @Nullable UUID imageId) {

    public CartVariant {
        optionValues = List.copyOf(optionValues);
    }
}
