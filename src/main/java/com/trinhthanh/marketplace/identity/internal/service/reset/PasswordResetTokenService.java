package com.trinhthanh.marketplace.identity.internal.service.reset;

import com.trinhthanh.marketplace.identity.event.PasswordResetRequestedEvent;
import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.internal.entity.User;
import com.trinhthanh.marketplace.identity.internal.entity.enums.AccountStatus;
import com.trinhthanh.marketplace.identity.internal.repository.PasswordResetTokenRepository;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
import com.trinhthanh.marketplace.identity.internal.service.OpaqueTokens;
import com.trinhthanh.marketplace.identity.internal.service.UserLocks;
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
import org.springframework.transaction.interceptor.TransactionAspectSupport;

/** The writes of Password reset, each one transaction: issue a Reset link, and use one up (see {@link PasswordResetService}). */
@Service
public class PasswordResetTokenService {

    /** A Reset link is valid for 30 minutes (security.md#login-and-account). */
    static final Duration LIFETIME = Duration.ofMinutes(30);

    private final PasswordResetTokenRepository tokens;
    private final UserRepository users;
    private final UserLocks locks;
    private final SessionService sessions;
    private final EmailChangeWriter emailChangeCodes;
    private final ApplicationEventPublisher events;
    private final AdminBootstrapService adminBootstrap;
    private final Clock clock;

    public PasswordResetTokenService(
            PasswordResetTokenRepository tokens,
            UserRepository users,
            UserLocks locks,
            SessionService sessions,
            EmailChangeWriter emailChangeCodes,
            ApplicationEventPublisher events,
            AdminBootstrapService adminBootstrap,
            Clock clock) {
        this.tokens = tokens;
        this.users = users;
        this.locks = locks;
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
        String token = OpaqueTokens.generate();
        String hash = OpaqueTokens.hash(token);
        Instant now = clock.instant();
        Instant expiresAt = now.plus(LIFETIME);
        Optional<User> user = users.findByEmail(email);
        if (user.isEmpty()) {
            return;
        }
        if (user.get().isSuspended()) {
            // A suspended User is treated like an unknown email: nothing is stored or sent, so a reset can't
            // be used to get back in, and a link issued earlier is left as it was (ticket 05).
            return;
        }
        UUID userId = user.get().getId();
        // The token row first, then the User row (concurrency.md#locking-rule): a submit consumes the token before it
        // touches the User, so taking them the other way round deadlocks with it.
        tokens.upsert(UuidV7.at(now), userId, hash, expiresAt, now);
        if (locks.tryLock(userId)
                .filter(u -> u.status() == AccountStatus.ACTIVE)
                .isEmpty()) {
            // Suspended after the check above: the lock re-checked the status. Nothing is stored or sent, so the
            // upsert rolls back and an earlier link stays as it was (concurrency.md#conditional-updates).
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            return;
        }
        events.publishEvent(
                new PasswordResetRequestedEvent(new UserId(userId), user.get().getEmail(), token, expiresAt));
    }

    /**
     * Uses the token up and sets the User's password. Signs every Session out, lifts the Login lockout, and counts as
     * Email verification. Nothing changes unless the token is valid and the User is not suspended, because one transaction covers all of it.
     *
     * @throws DomainException {@code IDENTITY_RESET_TOKEN_INVALID} (422) for a token that is unknown, expired, used or
     *     replaced
     * @throws DomainException {@code IDENTITY_ACCOUNT_SUSPENDED} (403) for a suspended User; the link stays unused
     */
    @Transactional
    public void complete(String token, String newPasswordHash) {
        Instant now = clock.instant();
        UUID userId = tokens.consume(OpaqueTokens.hash(token), now)
                .orElseThrow(() -> new DomainException(IdentityErrorCode.IDENTITY_RESET_TOKEN_INVALID));
        // A Pending email was asked for by whoever held the account before: it goes with the old password. It goes
        // first because a proof locks it before the User row, and this takes the locks in the same order, so the two
        // cannot deadlock. A refusal below rolls the deletion back too.
        emailChangeCodes.discard(EmailChangeWriter.Target.ofUser(new UserId(userId)));
        // The refusal rolls this transaction back, so the consumed link is unused again and works after Reinstatement.
        // The guard is in the UPDATE, and the row it touches stays locked, so the writes after it are safe too.
        if (users.updatePasswordHashIfActive(userId, newPasswordHash, now) == 0) {
            throw new DomainException(IdentityErrorCode.IDENTITY_ACCOUNT_SUSPENDED);
        }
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
