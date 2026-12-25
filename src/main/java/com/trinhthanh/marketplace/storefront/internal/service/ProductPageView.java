package com.trinhthanh.marketplace.storefront.internal.service;

import com.trinhthanh.marketplace.shared.money.Money;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A visible Product as its page shows it. */
public record ProductPageView(
        UUID id,
        String slug,
        String name,
        @Nullable String description,
        List<UUID> imageIds,
        List<UUID> categoryPath,
        List<Option> options,
        List<Variant> variants,
        Money minPrice,
        Money maxPrice,
        UUID shopId,
        String shopSlug,
        String shopName,
        @Nullable UUID shopLogoImageId,
        @Nullable BigDecimal rating,
        long reviewCount) {

    public ProductPageView {
        imageIds = List.copyOf(imageIds);
        categoryPath = List.copyOf(categoryPath);
        options = List.copyOf(options);
        variants = List.copyOf(variants);
    }

    /** An Option with its values in order. */
    public record Option(UUID id, String name, List<Value> values) {

        public Option {
            values = List.copyOf(values);
        }
    }

    /** One value of an Option. */
    public record Value(UUID id, String value) {}

    /** A Variant; it is in stock when {@code available} is above zero. */
    public record Variant(
            UUID id,
            List<UUID> optionValueIds,
            Money price,
            @Nullable UUID imageId,
            int available) {

        public Variant {
            optionValueIds = List.copyOf(optionValueIds);
        }
    }
}
