package com.trinhthanh.marketplace.inventory.event;

import java.util.UUID;

/**
 * A snapshot of a Variant's Stock after a write. The {@code version} strictly increases with every write to the
 * Stock, so a listener applies a snapshot only if it is newer than the one it holds.
 *
 * @param available the quantity a Buyer can still reserve (On-hand minus reserved)
 */
public record StockChangedEvent(UUID variantId, long version, int available) {}
