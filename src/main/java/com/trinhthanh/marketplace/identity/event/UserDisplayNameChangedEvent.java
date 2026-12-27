package com.trinhthanh.marketplace.identity.event;

import com.trinhthanh.marketplace.identity.id.UserId;
import java.time.Instant;

/** A User's display name changed to {@code displayName}. Delivery is at least once and not ordered. */
public record UserDisplayNameChangedEvent(UserId userId, String displayName, Instant changedAt) {}
