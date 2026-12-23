package com.trinhthanh.marketplace.cart.internal.web.buyer.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** Add a Variant to the Cart. {@code quantity} is at least 1 and has no upper bound of its own: the available quantity is the limit. */
public record AddCartItemRequest(
        @NotNull UUID variantId, @NotNull @Min(1) Integer quantity) {}
