package com.trinhthanh.marketplace.order.internal.web.seller.request;

import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/** How an Order was shipped. Both values are optional. */
public record ShipRequest(
        @Nullable @Size(max = 100) String carrierName,
        @Nullable @Size(max = 100) String trackingNumber) {}
