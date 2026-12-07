package com.trinhthanh.marketplace.identity;

import com.trinhthanh.marketplace.shared.id.UserId;
import java.time.Instant;
import org.springframework.modulith.NamedInterface;

/**
 * A User was suspended. Carries no reason: only Admins may see it. Delivery is at least once, so listeners must be
 * idempotent.
 */
@NamedInterface("events")
public record UserSuspendedEvent(UserId userId, Instant suspendedAt) {}
