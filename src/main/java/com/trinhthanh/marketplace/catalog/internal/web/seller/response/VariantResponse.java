package com.trinhthanh.marketplace.catalog.internal.web.seller.response;

import com.trinhthanh.marketplace.catalog.internal.service.VariantView;
import com.trinhthanh.marketplace.shared.image.ImageResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.shared.money.Money;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A Variant: its option value IDs, SKU, price, own Image (or null) and On-hand quantity. */
public record VariantResponse(
        UUID id,
        List<UUID> optionValueIds,
        String sku,
        Money price,
        @Nullable ImageResponse image,
        int onHand) {

    public VariantResponse {
        optionValueIds = List.copyOf(optionValueIds);
    }

    public static VariantResponse from(VariantView variant, ImageUrls imageUrls) {
        return new VariantResponse(
                variant.id(),
                variant.optionValueIds(),
                variant.sku(),
                variant.price(),
                imageUrls.ofNullable(variant.imageId()),
                variant.onHand());
    }
}
