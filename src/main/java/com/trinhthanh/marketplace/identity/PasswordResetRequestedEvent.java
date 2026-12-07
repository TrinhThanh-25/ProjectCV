package com.trinhthanh.marketplace.identity;

import com.trinhthanh.marketplace.shared.id.UserId;
import java.time.Instant;
import org.springframework.modulith.NamedInterface;

/**
 * A User asked for a Reset link: published only for a known email. It carries the plaintext {@code token}, because
 * {@code notification} cannot ask {@code user} for it (ADR-0026). Never log it. Delivery is at least once, so a
 * listener may see it twice, with the same token.
 */
@NamedInterface("events")
public record PasswordResetRequestedEvent(UserId userId, String email, String token, Instant expiresAt) {

    /** Keeps the token out of logs and exception messages that print the event. */
    @Override
    public String toString() {
        return "PasswordResetRequestedEvent[userId=" + userId + ", expiresAt=" + expiresAt + "]";
    }
}
