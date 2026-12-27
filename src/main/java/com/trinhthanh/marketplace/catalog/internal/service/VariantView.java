package com.trinhthanh.marketplace.catalog.internal.service;

import com.trinhthanh.marketplace.catalog.internal.entity.Variant;
import com.trinhthanh.marketplace.shared.money.Money;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A Variant as the web layer sees it. {@code onHand} is {@code available + reserved}. */
public record VariantView(
        UUID id,
        List<UUID> optionValueIds,
        String sku,
        Money price,
        @Nullable UUID imageId,
        int onHand) {

    public VariantView {
        optionValueIds = List.copyOf(optionValueIds);
    }

    /** The one place a Variant becomes a view; the Option value IDs come out sorted. */
    static VariantView of(Variant variant, Collection<UUID> optionValueIds, int onHand) {
        return new VariantView(
                variant.getId(),
                optionValueIds.stream().sorted().toList(),
                variant.getSku(),
                variant.getPrice(),
                variant.getImageId(),
                onHand);
    }
}
