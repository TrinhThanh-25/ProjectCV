package com.trinhthanh.marketplace.order.internal.web.buyer.request;

import jakarta.validation.constraints.Pattern;
import org.jspecify.annotations.Nullable;

/** The filter of {@code GET /api/v1/me/orders}: one Order status, or none for every status but {@code EXPIRED}. */
public record OrderListParams(
        @Pattern(
                regexp = "AWAITING_PAYMENT|AWAITING_CONFIRMATION|CONFIRMED|SHIPPED|COMPLETED|CANCELLED|EXPIRED",
                message = "must be an Order status")
        @Nullable String status) {}
