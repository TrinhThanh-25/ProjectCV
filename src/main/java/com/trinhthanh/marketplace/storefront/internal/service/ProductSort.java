package com.trinhthanh.marketplace.storefront.internal.service;

import java.util.Arrays;
import java.util.Optional;

/** The orders of the Product list, by the name the query parameter {@code sort} carries. */
public enum ProductSort {
    NEWEST("newest"),
    PRICE_ASC("priceAsc"),
    PRICE_DESC("priceDesc"),
    RATING_DESC("ratingDesc");

    private final String parameter;

    ProductSort(String parameter) {
        this.parameter = parameter;
    }

    public String parameter() {
        return parameter;
    }

    public static Optional<ProductSort> of(String parameter) {
        return Arrays.stream(values())
                .filter(s -> s.parameter.equals(parameter))
                .findFirst();
    }
}
