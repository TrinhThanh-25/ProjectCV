package com.trinhthanh.marketplace.order.internal.service;

import com.trinhthanh.marketplace.order.internal.repository.OrderItemRow;
import com.trinhthanh.marketplace.order.internal.repository.OrderRepository;
import com.trinhthanh.marketplace.order.internal.repository.OrderSummaryRow;
import com.trinhthanh.marketplace.shop.api.ShopApi;
import com.trinhthanh.marketplace.shop.api.ShopSummary;
import com.trinhthanh.marketplace.shop.id.ShopId;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/** Turns a page of Order rows into list views with two more queries: their items, and one {@link ShopApi#shops} call. */
final class OrderSummaries {

    private OrderSummaries() {}

    static List<OrderSummaryView> of(List<OrderSummaryRow> rows, OrderRepository orders, ShopApi shops) {
        if (rows.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<OrderSummaryView.Item>> itemsByOrder =
                orders.itemsOf(rows.stream().map(OrderSummaryRow::id).toList()).stream()
                        .collect(Collectors.groupingBy(
                                OrderItemRow::orderId,
                                Collectors.mapping(
                                        item -> new OrderSummaryView.Item(
                                                item.productName(),
                                                item.optionValues(),
                                                item.imageId(),
                                                item.quantity()),
                                        Collectors.toList())));
        Map<ShopId, ShopSummary> shopsById = shops.shops(
                rows.stream().map(row -> new ShopId(row.shopId())).distinct().toList());
        return rows.stream()
                .map(row -> {
                    // The foreign key keeps an Order's Shop, and Shops are never deleted.
                    ShopSummary shop =
                            Objects.requireNonNull(shopsById.get(new ShopId(row.shopId())), "Order of an unknown Shop");
                    return new OrderSummaryView(
                            row.id(),
                            row.shopId(),
                            shop.name(),
                            shop.slug(),
                            row.status().name(),
                            row.placedAt(),
                            row.payableTotal().toMoney(),
                            itemsByOrder.getOrDefault(row.id(), List.of()));
                })
                .toList();
    }
}
