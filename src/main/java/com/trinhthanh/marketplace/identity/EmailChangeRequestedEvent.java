package com.trinhthanh.marketplace.identity;

import java.time.Instant;
import org.springframework.modulith.NamedInterface;

/**
 * A User started an Email change: {@code code} must be sent to {@code pendingEmail}. It carries the plaintext code,
 * because {@code notification} cannot ask {@code identity} for it (ADR-0026). Never log it. Delivery is at least once,
 * so a listener may see it twice, with the same code.
 */
@NamedInterface("events")
public record EmailChangeRequestedEvent(UserId userId, String pendingEmail, String code, Instant expiresAt) {

    /** Keeps the code and the address out of logs and exception messages that print the event. */
    @Override
    public String toString() {
        return "EmailChangeRequestedEvent[userId=" + userId + ", expiresAt=" + expiresAt + "]";
    }
}
