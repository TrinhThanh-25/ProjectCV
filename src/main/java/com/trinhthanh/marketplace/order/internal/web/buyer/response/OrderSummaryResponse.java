package com.trinhthanh.marketplace.order.internal.web.buyer.response;

import com.trinhthanh.marketplace.order.internal.service.OrderSummaryView;
import com.trinhthanh.marketplace.shared.image.ImageResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.shared.money.Money;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One Order of the Buyer's list. */
public record OrderSummaryResponse(
        UUID id, OrderShopResponse shop, String status, Instant placedAt, Money payableTotal, List<Item> items) {

    public OrderSummaryResponse {
        items = List.copyOf(items);
    }

    public static OrderSummaryResponse from(OrderSummaryView view, ImageUrls imageUrls) {
        return new OrderSummaryResponse(
                view.id(),
                new OrderShopResponse(view.shopId(), view.shopName(), view.shopSlug()),
                view.status(),
                view.placedAt(),
                view.payableTotal(),
                view.items().stream()
                        .map(item -> new Item(
                                item.productName(),
                                item.optionValues(),
                                imageUrls.ofNullable(item.imageId()),
                                item.quantity()))
                        .toList());
    }

    /** One Order item as the list shows it. */
    public record Item(
            String productName,
            List<String> optionValues,
            @Nullable ImageResponse image,
            int quantity) {

        public Item {
            optionValues = List.copyOf(optionValues);
        }
    }
}
