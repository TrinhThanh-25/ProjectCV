package com.trinhthanh.marketplace.identity;

import java.time.Instant;
import org.springframework.modulith.NamedInterface;

/**
 * A User's email switched to a Pending email they proved. Delivery is at least once. Never log the addresses.
 */
@NamedInterface("events")
public record UserEmailChangedEvent(UserId userId, String oldEmail, String newEmail, Instant changedAt) {

    /** Keeps the addresses out of logs and exception messages that print the event. */
    @Override
    public String toString() {
        return "UserEmailChangedEvent[userId=" + userId + ", changedAt=" + changedAt + "]";
    }
}
