package com.trinhthanh.marketplace.catalog.internal.service;

import com.trinhthanh.marketplace.catalog.internal.entity.ProductOption;
import java.util.List;
import java.util.UUID;

/** An Option with its values in order, as the web layer sees it. */
public record OptionView(UUID id, String name, List<ValueView> values) {

    /** One Option value. */
    public record ValueView(UUID id, String value) {}

    public OptionView {
        values = List.copyOf(values);
    }

    static OptionView from(ProductOption option) {
        return new OptionView(
                option.getId(),
                option.getName(),
                option.getValues().stream()
                        .map(value -> new ValueView(value.getId(), value.getValue()))
                        .toList());
    }
}
