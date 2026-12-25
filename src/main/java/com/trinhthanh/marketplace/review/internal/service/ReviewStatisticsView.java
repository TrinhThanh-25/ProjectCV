package com.trinhthanh.marketplace.review.internal.service;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import org.jspecify.annotations.Nullable;

/** A Product's rating statistics. {@code average} is null with no reviews; {@code breakdown} maps each star, 1 to 5, to its count. */
public record ReviewStatisticsView(@Nullable BigDecimal average, long count, Map<Integer, Long> breakdown) {

    public ReviewStatisticsView {
        breakdown = Collections.unmodifiableMap(new TreeMap<>(breakdown));
    }
}
