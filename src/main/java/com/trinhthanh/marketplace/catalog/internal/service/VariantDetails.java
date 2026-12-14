package com.trinhthanh.marketplace.catalog.internal.service;

import com.trinhthanh.marketplace.shared.money.Money;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** What a Seller sets on a Variant. {@code optionValueIds} is used on create only: a combination never changes. */
public record VariantDetails(
        List<UUID> optionValueIds,
        String sku,
        Money price,
        @Nullable UUID imageId,
        int onHand) {

    public VariantDetails {
        optionValueIds = List.copyOf(optionValueIds);
    }
}
