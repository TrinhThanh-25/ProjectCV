package com.trinhthanh.marketplace.user;

import com.trinhthanh.marketplace.shared.id.UserId;
import java.time.Instant;

/**
 * A User was suspended. Carries no reason: only Admins may see it. Delivery is at least once, so listeners must be
 * idempotent.
 */
public record UserSuspendedEvent(UserId userId, Instant suspendedAt) {}
