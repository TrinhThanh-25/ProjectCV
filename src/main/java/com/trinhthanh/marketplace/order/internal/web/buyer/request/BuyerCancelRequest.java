package com.trinhthanh.marketplace.order.internal.web.buyer.request;

import com.trinhthanh.marketplace.order.internal.service.BuyerCancelReason;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/** A Buyer's cancellation. Both values are optional. */
public record BuyerCancelRequest(
        @Nullable BuyerCancelReason reason,
        @Nullable @Size(max = 500) String note) {}
