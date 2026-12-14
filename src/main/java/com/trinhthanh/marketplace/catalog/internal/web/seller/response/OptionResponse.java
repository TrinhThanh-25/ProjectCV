package com.trinhthanh.marketplace.catalog.internal.web.seller.response;

import com.trinhthanh.marketplace.catalog.internal.service.OptionView;
import java.util.List;
import java.util.UUID;

/** An Option with its values in order. */
public record OptionResponse(UUID id, String name, List<ValueResponse> values) {

    /** One Option value. */
    public record ValueResponse(UUID id, String value) {}

    public OptionResponse {
        values = List.copyOf(values);
    }

    public static OptionResponse from(OptionView option) {
        return new OptionResponse(
                option.id(),
                option.name(),
                option.values().stream()
                        .map(value -> new ValueResponse(value.id(), value.value()))
                        .toList());
    }
}
