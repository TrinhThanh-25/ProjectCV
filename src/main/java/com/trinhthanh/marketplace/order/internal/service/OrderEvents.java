package com.trinhthanh.marketplace.order.internal.service;

import com.trinhthanh.marketplace.order.event.OrderCancelledEvent;
import com.trinhthanh.marketplace.order.event.OrderPlacedEvent;
import com.trinhthanh.marketplace.order.event.OrderShippedEvent;
import com.trinhthanh.marketplace.order.internal.entity.Order;
import com.trinhthanh.marketplace.order.internal.entity.enums.CancelReason;
import com.trinhthanh.marketplace.order.internal.entity.enums.CancelledBy;
import com.trinhthanh.marketplace.shop.api.ShopApi;
import com.trinhthanh.marketplace.shop.api.ShopSummary;
import com.trinhthanh.marketplace.shop.id.ShopId;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/** Publishes the events the Order emails are sent from, in the caller's transaction: only after a row changed. */
@Component
class OrderEvents {

    private final ShopApi shops;
    private final ApplicationEventPublisher publisher;

    OrderEvents(ShopApi shops, ApplicationEventPublisher publisher) {
        this.shops = shops;
        this.publisher = publisher;
    }

    void placed(Collection<Order> placed) {
        for (Order order : placed) {
            ShopSummary shop = shop(order);
            publisher.publishEvent(new OrderPlacedEvent(
                    order.getId(),
                    order.getCheckoutId(),
                    order.getBuyerId(),
                    order.getShopId(),
                    shop.owner().value(),
                    shop.name(),
                    order.getPayableTotal()));
        }
    }

    void shipped(Order order) {
        publisher.publishEvent(new OrderShippedEvent(
                order.getId(),
                order.getBuyerId(),
                shop(order).name(),
                order.getCarrierName(),
                order.getTrackingNumber()));
    }

    void cancelled(Order order, CancelledBy by, @Nullable CancelReason reason) {
        ShopSummary shop = shop(order);
        publisher.publishEvent(new OrderCancelledEvent(
                order.getId(),
                order.getBuyerId(),
                shop.owner().value(),
                shop.name(),
                by.name(),
                reason == null ? null : reason.name()));
    }

    private ShopSummary shop(Order order) {
        ShopId id = new ShopId(order.getShopId());
        return Objects.requireNonNull(shops.shops(List.of(id)).get(id));
    }
}
