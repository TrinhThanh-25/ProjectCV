package com.trinhthanh.marketplace.order.event;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * An Order became CANCELLED. Published once, by the transition that changed it. {@code cancelledBy} is {@code BUYER}
 * or {@code SELLER}; {@code reason} is the reason's name, null when a Buyer gave none. The note is not carried.
 */
public record OrderCancelledEvent(
        UUID orderId,
        UUID buyerId,
        UUID shopOwnerId,
        String shopName,
        String cancelledBy,
        @Nullable String reason) {}
