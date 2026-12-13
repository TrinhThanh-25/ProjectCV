package com.trinhthanh.marketplace.identity;

import java.time.Instant;
import org.springframework.modulith.NamedInterface;

/** A User's display name changed to {@code displayName}. Delivery is at least once and not ordered. */
@NamedInterface("events")
public record UserDisplayNameChangedEvent(UserId userId, String displayName, Instant changedAt) {}
