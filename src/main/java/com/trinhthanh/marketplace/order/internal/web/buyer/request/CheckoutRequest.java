package com.trinhthanh.marketplace.order.internal.web.buyer.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Check out the selected Cart items, or with {@code buyNow} one Variant. {@code paymentMethod} accepts only {@code COD}
 * until {@code momo-payment}; a string, so that any other value is a validation failure rather than an unreadable body.
 */
public record CheckoutRequest(
        @NotNull UUID addressId,
        @NotNull @Pattern(regexp = "^COD$") String paymentMethod,
        @Nullable @Valid BuyNow buyNow) {

    /** One Variant to buy instead of the Cart, with the vouchers to use on it. */
    public record BuyNow(
            @NotNull UUID variantId,
            @NotNull @Min(1) Integer quantity,
            @Nullable UUID shopVoucherId,
            @Nullable UUID platformVoucherId) {}
}
