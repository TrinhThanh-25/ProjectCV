package com.trinhthanh.marketplace.engagement.event;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.shop.id.ShopId;

/**
 * A snapshot of one Follow after its status changed, never published for a no-op. The {@code version} strictly increases
 * with every change of the row, so a listener applies a snapshot only if it is newer than the one it holds.
 *
 * @param following whether the User follows the Shop now
 */
public record FollowChangedEvent(UserId userId, ShopId shopId, boolean following, long version) {}
