package com.trinhthanh.marketplace.identity.internal.service.verification;

import com.trinhthanh.marketplace.identity.event.EmailVerificationRequestedEvent;
import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.internal.entity.EmailVerificationCode;
import com.trinhthanh.marketplace.identity.internal.repository.EmailVerificationCodeRepository;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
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
    private final VerificationCodes verificationCodes;
    private final ApplicationEventPublisher events;
    private final AdminBootstrapService adminBootstrap;
    private final Clock clock;

    public VerificationCodeService(
            EmailVerificationCodeRepository codes,
            UserRepository users,
            VerificationCodes verificationCodes,
            ApplicationEventPublisher events,
            AdminBootstrapService adminBootstrap,
            Clock clock) {
        this.codes = codes;
        this.users = users;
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
        String code = verificationCodes.generate();
        Instant expiresAt = clock.instant().plus(LIFETIME);
        String hash = verificationCodes.hash(code);
        if (codes.replaceCode(userId.value(), hash, expiresAt, clock.instant()) == 0) {
            codes.save(EmailVerificationCode.issue(userId.value(), hash, expiresAt));
        }
        events.publishEvent(new EmailVerificationRequestedEvent(userId, email, code, expiresAt));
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
        var user = users.findById(userId.value())
                .orElseThrow(() -> new DomainException(IdentityErrorCode.IDENTITY_USER_NOT_FOUND));
        if (user.isEmailVerified()) {
            throw new DomainException(IdentityErrorCode.IDENTITY_EMAIL_ALREADY_VERIFIED);
        }
        return storeAndPublish(userId, user.getEmail());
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
            return Check.EXPIRED;
        }
        Optional<EmailVerificationCode> stored = codes.findByUserId(userId.value());
        if (stored.isEmpty()) {
            return Check.EXPIRED;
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

    /** Deletes one batch of Verification codes that expired before {@code cutoff}. Returns how many went. */
    @Transactional
    public int deleteExpiredBatch(Instant cutoff, int batchSize) {
        return codes.deleteExpiredBatch(cutoff, batchSize);
    }
}
