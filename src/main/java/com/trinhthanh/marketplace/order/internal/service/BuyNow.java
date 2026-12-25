package com.trinhthanh.marketplace.order.internal.service;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** The one Variant a Buyer buys instead of checking out the Cart, with the vouchers to use on it. */
public record BuyNow(
        UUID variantId,
        int quantity,
        @Nullable UUID shopVoucherId,
        @Nullable UUID platformVoucherId) {}
