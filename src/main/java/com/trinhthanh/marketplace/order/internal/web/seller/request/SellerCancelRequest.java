package com.trinhthanh.marketplace.order.internal.web.seller.request;

import com.trinhthanh.marketplace.order.internal.service.SellerCancelReason;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/** A Seller's cancellation: the reason is required. */
public record SellerCancelRequest(
        @NotNull SellerCancelReason reason,
        @Nullable @Size(max = 500) String note) {}
