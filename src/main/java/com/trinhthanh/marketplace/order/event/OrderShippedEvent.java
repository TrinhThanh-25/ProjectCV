package com.trinhthanh.marketplace.order.event;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** An Order became SHIPPED. Published once, by the transition that changed it. */
public record OrderShippedEvent(
        UUID orderId,
        UUID buyerId,
        String shopName,
        @Nullable String carrierName,
        @Nullable String trackingNumber) {}
