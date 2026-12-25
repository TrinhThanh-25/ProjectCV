package com.trinhthanh.marketplace.order.event;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * An Order became COMPLETED. Published once, by the transition that changed it. {@code buyerId} and {@code completedAt}
 * and each item's {@code orderItemId}, {@code productName}, {@code optionValues} and {@code imageId} were added for
 * {@code review}, which counts its Review window from {@code completedAt}.
 */
public record OrderCompletedEvent(UUID orderId, UUID shopId, List<ItemEvent> items, UUID buyerId, Instant completedAt) {

    public record ItemEvent(
            UUID variantId,
            UUID productId,
            int quantity,
            UUID orderItemId,
            String productName,
            List<String> optionValues,
            @Nullable UUID imageId) {

        public ItemEvent {
            optionValues = List.copyOf(optionValues);
        }
    }
}
