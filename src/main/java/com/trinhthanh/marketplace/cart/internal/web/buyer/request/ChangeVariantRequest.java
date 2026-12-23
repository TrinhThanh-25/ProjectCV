package com.trinhthanh.marketplace.cart.internal.web.buyer.request;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** Switch a Cart item to another Variant of the same Product. */
public record ChangeVariantRequest(@NotNull UUID variantId) {}
