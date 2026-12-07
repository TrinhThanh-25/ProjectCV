package com.trinhthanh.marketplace.identity;

import com.trinhthanh.marketplace.shared.id.UserId;
import java.time.Instant;
import org.springframework.modulith.NamedInterface;

/** A suspended User was reinstated. Delivery is at least once, so listeners must be idempotent. */
@NamedInterface("events")
public record UserReinstatedEvent(UserId userId, Instant reinstatedAt) {}
