package com.trinhthanh.marketplace.order.internal.web.admin.request;

import jakarta.validation.constraints.Pattern;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** The filters of {@code GET /api/v1/admin/orders}: each narrows the list when given. */
public record AdminOrderListParams(
        @Pattern(
                regexp = "AWAITING_PAYMENT|AWAITING_CONFIRMATION|CONFIRMED|SHIPPED|COMPLETED|CANCELLED|EXPIRED",
                message = "must be an Order status")
        @Nullable String status,

        @Nullable UUID shopId,
        @Nullable UUID buyerId) {}
