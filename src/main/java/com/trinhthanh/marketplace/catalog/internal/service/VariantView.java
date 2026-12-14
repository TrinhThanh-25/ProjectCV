package com.trinhthanh.marketplace.catalog.internal.service;

import com.trinhthanh.marketplace.shared.money.Money;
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
}
