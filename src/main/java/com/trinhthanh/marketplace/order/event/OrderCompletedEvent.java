package com.trinhthanh.marketplace.order.event;

import java.util.List;
import java.util.UUID;

/** An Order became COMPLETED. Published once, by the transition that changed it. */
public record OrderCompletedEvent(UUID orderId, UUID shopId, List<ItemEvent> items) {

    public record ItemEvent(UUID variantId, UUID productId, int quantity) {}
}
