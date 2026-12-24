package com.trinhthanh.marketplace.order.internal.service;

import com.trinhthanh.marketplace.shared.money.Money;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One Order of a Buyer's list: its Shop, status, placed time, payable amount and items. */
public record OrderSummaryView(
        UUID id,
        UUID shopId,
        String shopName,
        String shopSlug,
        String status,
        Instant placedAt,
        Money payableTotal,
        List<Item> items) {

    public OrderSummaryView {
        items = List.copyOf(items);
    }

    /** One Order item as the list shows it. */
    public record Item(
            String productName,
            List<String> optionValues,
            @Nullable UUID imageId,
            int quantity) {

        public Item {
            optionValues = List.copyOf(optionValues);
        }
    }
}
