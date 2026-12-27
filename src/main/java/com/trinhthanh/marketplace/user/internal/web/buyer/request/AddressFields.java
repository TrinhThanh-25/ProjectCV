package com.trinhthanh.marketplace.user.internal.web.buyer.request;

import org.jspecify.annotations.Nullable;

/** Trimming shared by the Address request bodies: a field is validated and stored as it is after trimming. */
public final class AddressFields {

    private AddressFields() {}

    /** A missing field stays null, so that {@code @NotNull} or {@code @NotBlank} reports it. */
    static @Nullable String trim(@Nullable String value) {
        return value == null ? null : value.strip();
    }
}
