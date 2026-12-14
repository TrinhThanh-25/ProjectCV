package com.trinhthanh.marketplace.identity.event;

import com.trinhthanh.marketplace.identity.id.UserId;
import java.time.Instant;

/** A suspended User was reinstated. Delivery is at least once, so listeners must be idempotent. */
public record UserReinstatedEvent(UserId userId, Instant reinstatedAt) {}
