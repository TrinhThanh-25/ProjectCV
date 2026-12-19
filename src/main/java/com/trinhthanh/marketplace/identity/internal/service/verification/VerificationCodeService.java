package com.trinhthanh.marketplace.identity.internal.service.verification;

import com.trinhthanh.marketplace.identity.event.EmailVerificationRequestedEvent;
import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.internal.entity.EmailVerificationCode;
import com.trinhthanh.marketplace.identity.internal.repository.EmailVerificationCodeRepository;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
import com.trinhthanh.marketplace.identity.internal.service.LockedUser;
import com.trinhthanh.marketplace.identity.internal.service.UserLocks;
import com.trinhthanh.marketplace.identity.internal.service.UuidV7;
import com.trinhthanh.marketplace.identity.internal.service.admin.AdminBootstrapService;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The writes of Email verification, each one transaction: issue a Verification code, and check one. Checking returns
 * what happened instead of throwing, so the guess it counted is kept (see {@link EmailVerificationService}).
 */
@Service
public class VerificationCodeService {

    /** A code is valid for 5 minutes (security.md#login-and-account). */
    static final Duration LIFETIME = Duration.ofMinutes(5);

    /** The 5th wrong guess burns the code. */
    static final int MAX_ATTEMPTS = 5;

    /** A new code and when it stops working. {@code code} is the plaintext, for the event only. */
    public record IssuedCode(String code, Instant expiresAt) {}

    /** What came of checking a typed code. */
    public enum Check {
        VERIFIED,
        WRONG,
        EXPIRED
    }

    private final EmailVerificationCodeRepository codes;
    private final UserRepository users;
    private final UserLocks locks;
    private final VerificationCodes verificationCodes;
    private final ApplicationEventPublisher events;
    private final AdminBootstrapService adminBootstrap;
    private final Clock clock;

    public VerificationCodeService(
            EmailVerificationCodeRepository codes,
            UserRepository users,
            UserLocks locks,
            VerificationCodes verificationCodes,
            ApplicationEventPublisher events,
            AdminBootstrapService adminBootstrap,
            Clock clock) {
        this.codes = codes;
        this.users = users;
        this.locks = locks;
        this.verificationCodes = verificationCodes;
        this.events = events;
        this.adminBootstrap = adminBootstrap;
        this.clock = clock;
    }

    /**
     * Stores a fresh code for the User, replacing the last one, and publishes it for sending to {@code email}. Joins
     * the caller's transaction, so the code sent at register commits with the account.
     */
    @Transactional
    public IssuedCode send(UserId userId, String email) {
        return storeAndPublish(userId, email);
    }

    private IssuedCode storeAndPublish(UserId userId, String email) {
        IssuedCode issued = store(userId);
        events.publishEvent(new EmailVerificationRequestedEvent(userId, email, issued.code(), issued.expiresAt()));
        return issued;
    }

    private IssuedCode store(UserId userId) {
        String code = verificationCodes.generate();
        Instant now = clock.instant();
        Instant expiresAt = now.plus(LIFETIME);
        codes.upsert(UuidV7.at(now), userId.value(), verificationCodes.hash(code), expiresAt, now);
        return new IssuedCode(code, expiresAt);
    }

    /** Whether the User's email is already verified, so there is nothing to send. */
    @Transactional(readOnly = true)
    public boolean isVerified(UserId userId) {
        return users.existsByIdAndEmailVerifiedAtIsNotNull(userId.value());
    }

    /**
     * Replaces the User's code with a new one and publishes it for sending. The old code stops working, because there
     * is one row per User.
     *
     * @throws DomainException {@code IDENTITY_EMAIL_ALREADY_VERIFIED} (409)
     */
    @Transactional
    public IssuedCode request(UserId userId) {
        // The code row first, as a proof takes it before the User row (concurrency.md#locking-rule). Then the User row:
        // a verification or a Reset that verified the email while this waited is seen on the locked row, and the
        // refusal rolls the stored code back, so no code is left (or mailed) for a verified User.
        IssuedCode issued = store(userId);
        LockedUser user = locks.lock(userId.value());
        if (user.verified()) {
            throw new DomainException(IdentityErrorCode.IDENTITY_EMAIL_ALREADY_VERIFIED);
        }
        events.publishEvent(
                new EmailVerificationRequestedEvent(userId, user.email(), issued.code(), issued.expiresAt()));
        return issued;
    }

    /**
     * Checks the code a User typed. An email that is already verified needs no proof, so anything passes. Otherwise a
     * guess is counted first, atomically; when none is left the code is {@code EXPIRED}. A wrong guess that used the
     * last attempt is {@code EXPIRED} too, since no attempt remains. A right guess verifies the email and deletes the
     * code.
     */
    @Transactional
    public Check check(UserId userId, String typed) {
        if (users.existsByIdAndEmailVerifiedAtIsNotNull(userId.value())) {
            return Check.VERIFIED;
        }
        Instant now = clock.instant();
        if (codes.claimAttempt(userId.value(), MAX_ATTEMPTS, now) == 0) {
            return verifiedMeanwhile(userId);
        }
        Optional<EmailVerificationCode> stored = codes.findByUserId(userId.value());
        if (stored.isEmpty()) {
            return verifiedMeanwhile(userId);
        }
        if (!verificationCodes.matches(typed, stored.get().getCodeHash())) {
            // The guess that used the last attempt burned the code, so no attempt remains to answer WRONG with.
            return stored.get().getAttempts() >= MAX_ATTEMPTS ? Check.EXPIRED : Check.WRONG;
        }
        codes.deleteByUserId(userId.value());
        users.markEmailVerified(userId.value(), now);
        adminBootstrap.grantIfListed(userId);
        return Check.VERIFIED;
    }

    /**
     * No guess was left to count, or the code is gone. A correct check that held the code row verified the email and
     * deleted the code while this waited: that is the already-verified success, not an expired code.
     */
    private Check verifiedMeanwhile(UserId userId) {
        return users.existsByIdAndEmailVerifiedAtIsNotNull(userId.value()) ? Check.VERIFIED : Check.EXPIRED;
    }

    /** Deletes one batch of Verification codes that expired before {@code cutoff}. Returns how many went. */
    @Transactional
    public int deleteExpiredBatch(Instant cutoff, int batchSize) {
        return codes.deleteExpiredBatch(cutoff, batchSize);
    }
}
