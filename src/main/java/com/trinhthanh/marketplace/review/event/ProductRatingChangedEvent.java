package com.trinhthanh.marketplace.review.event;

import java.util.UUID;

/**
 * A snapshot of one Product's rating totals after a Review changed them. The {@code version} strictly increases with
 * every change, so a listener applies a snapshot only if it is newer than the one it holds (ADR: projection events are
 * versioned snapshots). The average is {@code ratingSum / ratingCount}.
 */
public record ProductRatingChangedEvent(UUID productId, UUID shopId, long ratingSum, long ratingCount, long version) {}
