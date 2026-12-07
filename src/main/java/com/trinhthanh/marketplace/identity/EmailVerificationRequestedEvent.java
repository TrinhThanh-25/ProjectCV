package com.trinhthanh.marketplace.identity;

import com.trinhthanh.marketplace.shared.id.UserId;
import java.time.Instant;
import org.springframework.modulith.NamedInterface;

/**
 * A User must be sent a Verification code: published at register and each time they ask for a new one. It carries the
 * plaintext {@code code}, because {@code notification} cannot ask {@code user} for it (ADR-0026). Never log it.
 * Delivery is at least once, so a listener may see it twice, with the same code.
 */
@NamedInterface("events")
public record EmailVerificationRequestedEvent(UserId userId, String email, String code, Instant expiresAt) {

    /** Keeps the code out of logs and exception messages that print the event. */
    @Override
    public String toString() {
        return "EmailVerificationRequestedEvent[userId=" + userId + ", expiresAt=" + expiresAt + "]";
    }
}
