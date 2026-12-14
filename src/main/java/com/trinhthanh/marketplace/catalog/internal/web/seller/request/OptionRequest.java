package com.trinhthanh.marketplace.catalog.internal.web.seller.request;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Add an Option: a name of 1–30 characters and 1–20 values of 1–50, unique ignoring case. Text is trimmed. */
public record OptionRequest(
        @NotBlank @Size(max = 30) String name,
        @NotNull @Size(min = 1, max = 20) List<@NotBlank @Size(max = 50) String> values) {

    public OptionRequest {
        name = name == null ? null : name.strip();
        values = values == null
                ? null
                : List.copyOf(values.stream().map(String::strip).toList());
    }

    @AssertTrue(message = "must not repeat a value, in any case") boolean isValuesDistinct() {
        return values == null
                || values.stream()
                                .filter(Objects::nonNull)
                                .map(v -> v.toLowerCase(Locale.ROOT))
                                .collect(java.util.stream.Collectors.toCollection(HashSet::new))
                                .size()
                        == values.stream().filter(Objects::nonNull).count();
    }
}
