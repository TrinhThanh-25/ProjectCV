package com.trinhthanh.marketplace.promotion.internal.web.buyer.request;

import jakarta.validation.constraints.Pattern;
import org.jspecify.annotations.Nullable;

/** The filter of the public voucher lists; {@code cursor} and {@code size} come with the page request. */
public record VoucherListParams(
        @Pattern(regexp = "active|upcoming", message = "must be active or upcoming") @Nullable String availability) {

    public boolean upcoming() {
        return "upcoming".equals(availability);
    }
}
