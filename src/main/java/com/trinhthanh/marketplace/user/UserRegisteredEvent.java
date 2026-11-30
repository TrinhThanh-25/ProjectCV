package com.trinhthanh.marketplace.user;

import com.trinhthanh.marketplace.shared.id.UserId;
import java.time.Instant;

/**
 * A new account was registered. Carries no token. {@code notification} projects it into its recipient directory
 * (email verification and reset). Delivery is at least once, so listeners must be idempotent.
 */
public record UserRegisteredEvent(UserId userId, String email, String displayName, Instant registeredAt) {}
