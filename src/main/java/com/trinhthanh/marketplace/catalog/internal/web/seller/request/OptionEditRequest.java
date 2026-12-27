package com.trinhthanh.marketplace.catalog.internal.web.seller.request;

import com.trinhthanh.marketplace.catalog.internal.service.OptionValueEdit;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Replace an Option: a name of 1–30 characters and 1–20 values of 1–50, unique ignoring case. Text is trimmed. */
public record OptionEditRequest(
        @NotBlank @Size(max = 30) String name,
        @NotNull @Size(min = 1, max = 20) List<@NotNull @Valid Value> values) {

    /** One value: with an {@code id} it renames that value, without one it adds a value. */
    public record Value(
            @Nullable UUID id, @NotBlank @Size(max = 50) String value) {
        public Value {
            value = value == null ? null : value.strip();
        }
    }

    public OptionEditRequest {
        name = name == null ? null : name.strip();
        values = values == null ? null : List.copyOf(values);
    }

    @AssertTrue(message = "must not repeat a value, in any case") boolean isValuesDistinct() {
        if (values == null) {
            return true;
        }
        var texts = values.stream()
                .filter(Objects::nonNull)
                .map(v -> v.value() == null ? "" : v.value().toLowerCase(Locale.ROOT))
                .toList();
        return new HashSet<>(texts).size() == texts.size();
    }

    public List<OptionValueEdit> edits() {
        return values.stream().map(v -> new OptionValueEdit(v.id(), v.value())).toList();
    }
}
