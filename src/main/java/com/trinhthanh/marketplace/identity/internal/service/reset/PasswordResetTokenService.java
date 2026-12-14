package com.trinhthanh.marketplace.identity.internal.service.reset;

import com.trinhthanh.marketplace.identity.event.PasswordResetRequestedEvent;
import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.internal.entity.User;
import com.trinhthanh.marketplace.identity.internal.repository.PasswordResetTokenRepository;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
import com.trinhthanh.marketplace.identity.internal.service.UuidV7;
import com.trinhthanh.marketplace.identity.internal.service.admin.AdminBootstrapService;
import com.trinhthanh.marketplace.identity.internal.service.session.SessionService;
import com.trinhthanh.marketplace.identity.internal.service.verification.EmailChangeWriter;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The writes of Password reset, each one transaction: issue a Reset link, and use one up (see {@link PasswordResetService}). */
@Service
public class PasswordResetTokenService {

    /** A Reset link is valid for 30 minutes (security.md#login-and-account). */
    static final Duration LIFETIME = Duration.ofMinutes(30);

    private final PasswordResetTokenRepository tokens;
    private final UserRepository users;
    private final SessionService sessions;
    private final EmailChangeWriter emailChangeCodes;
    private final ApplicationEventPublisher events;
    private final AdminBootstrapService adminBootstrap;
    private final Clock clock;

    public PasswordResetTokenService(
            PasswordResetTokenRepository tokens,
            UserRepository users,
            SessionService sessions,
            EmailChangeWriter emailChangeCodes,
            ApplicationEventPublisher events,
            AdminBootstrapService adminBootstrap,
            Clock clock) {
        this.tokens = tokens;
        this.users = users;
        this.sessions = sessions;
        this.emailChangeCodes = emailChangeCodes;
        this.events = events;
        this.adminBootstrap = adminBootstrap;
        this.clock = clock;
    }

    /**
     * Gives a registered email a new Reset link, replacing the last one, and publishes it for sending. An unknown email
     * gets the same lookup and token generation, and nothing is stored or published. The response is identical, but
     * a known email also writes a row, so response time is not equalised; that is accepted, as the mail goes out
     * asynchronously and the standards ask for no timing parity here (unlike login's dummy hash).
     */
    @Transactional
    public void issueFor(String email) {
        String token = ResetTokens.generate();
        String hash = ResetTokens.hash(token);
        Instant now = clock.instant();
        Instant expiresAt = now.plus(LIFETIME);
        Optional<User> user = users.findByEmail(email);
        if (user.isEmpty()) {
            return;
        }
        UUID userId = user.get().getId();
        tokens.upsert(UuidV7.at(now), userId, hash, expiresAt, now);
        events.publishEvent(
                new PasswordResetRequestedEvent(new UserId(userId), user.get().getEmail(), token, expiresAt));
    }

    /**
     * Uses the token up and sets the User's password. Signs every Session out, lifts the Login lockout, and counts as
     * Email verification. Nothing changes unless the token is valid, because one transaction covers all of it.
     *
     * @throws DomainException {@code IDENTITY_RESET_TOKEN_INVALID} (422) for a token that is unknown, expired, used or
     *     replaced
     */
    @Transactional
    public void complete(String token, String newPasswordHash) {
        Instant now = clock.instant();
        UUID userId = tokens.consume(ResetTokens.hash(token), now)
                .orElseThrow(() -> new DomainException(IdentityErrorCode.IDENTITY_RESET_TOKEN_INVALID));
        // A Pending email was asked for by whoever held the account before: it goes with the old password. It goes
        // first because a proof locks it before the User row, and this takes the locks in the same order, so the two
        // cannot deadlock. A refusal below rolls the deletion back too.
        emailChangeCodes.discard(new UserId(userId));
        // The update keeps the row locked, so the writes after it are safe too.
        users.updatePasswordHash(userId, newPasswordHash, now);
        users.resetFailedLogins(userId, now);
        users.markEmailVerified(userId, now);
        UserId user = new UserId(userId);
        adminBootstrap.grantIfListed(user);
        sessions.revokeAll(user);
    }

    /** Deletes one batch of Reset links that expired before {@code cutoff}. Returns how many went. */
    @Transactional
    public int deleteExpiredBatch(Instant cutoff, int batchSize) {
        return tokens.deleteExpiredBatch(cutoff, batchSize);
    }
}
