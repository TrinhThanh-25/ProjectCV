package com.trinhthanh.marketplace.review.internal.service;

import com.trinhthanh.marketplace.order.event.OrderCompletedEvent;
import com.trinhthanh.marketplace.review.internal.repository.ReviewableItemRepository;
import java.time.Clock;
import java.time.Instant;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;

/**
 * Records each Order item of a completed Order as reviewable. Delivery is at least once: an Order item already recorded
 * is left as it is, so a repeated event changes nothing.
 */
@Service
public class ReviewableItemService {

    private final ReviewableItemRepository items;
    private final ReviewWindow window;
    private final Clock clock;

    ReviewableItemService(ReviewableItemRepository items, ReviewWindow window, Clock clock) {
        this.items = items;
        this.window = window;
        this.clock = clock;
    }

    @ApplicationModuleListener
    void on(OrderCompletedEvent event) {
        Instant now = clock.instant();
        Instant windowEndsAt = event.completedAt().plus(window.value());
        for (OrderCompletedEvent.ItemEvent item : event.items()) {
            items.recordIfAbsent(
                    item.orderItemId(),
                    event.orderId(),
                    event.buyerId(),
                    event.shopId(),
                    item.productId(),
                    item.variantId(),
                    item.productName(),
                    item.optionValues().toArray(String[]::new),
                    item.imageId(),
                    event.completedAt(),
                    windowEndsAt,
                    now);
        }
    }
}
