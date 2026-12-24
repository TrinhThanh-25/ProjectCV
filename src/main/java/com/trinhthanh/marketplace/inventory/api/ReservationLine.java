package com.trinhthanh.marketplace.inventory.api;

import java.util.UUID;

/** One Variant's quantity to hold for one Order. */
public record ReservationLine(UUID orderId, UUID variantId, int quantity) {}
