package com.trinhthanh.marketplace.identity.event;

import com.trinhthanh.marketplace.identity.id.UserId;
import java.time.Instant;

/**
 * A User asked for a Reset link: published only for a known email. It carries the plaintext {@code token}, because
 * {@code notification} cannot ask {@code identity} for it (ADR-0026). Never log it. Delivery is at least once, so a
 * listener may see it twice, with the same token.
 */
public record PasswordResetRequestedEvent(UserId userId, String email, String token, Instant expiresAt) {

    /** Keeps the token out of logs and exception messages that print the event. */
    @Override
    public String toString() {
        return "PasswordResetRequestedEvent[userId=" + userId + ", expiresAt=" + expiresAt + "]";
    }
}
