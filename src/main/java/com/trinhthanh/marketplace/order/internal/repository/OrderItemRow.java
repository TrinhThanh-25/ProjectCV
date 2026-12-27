package com.trinhthanh.marketplace.order.internal.repository;

import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One Order item as an Order list shows it. */
public record OrderItemRow(
        UUID orderId,
        String productName,
        List<String> optionValues,
        @Nullable UUID imageId,
        int quantity) {

    public OrderItemRow {
        optionValues = List.copyOf(optionValues);
    }
}
