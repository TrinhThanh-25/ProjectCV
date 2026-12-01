package com.trinhthanh.marketplace.user.internal.service;

import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.user.EmailVerificationRequestedEvent;
import com.trinhthanh.marketplace.user.UserErrorCode;
import com.trinhthanh.marketplace.user.internal.entity.EmailVerificationCode;
import com.trinhthanh.marketplace.user.internal.repository.EmailVerificationCodeRepository;
import com.trinhthanh.marketplace.user.internal.repository.UserRepository;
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

    /** Stores a fresh code for the User, replacing the last one, and returns it. Joins the caller's transaction. */
    @Transactional
    public IssuedCode issue(UserId userId) {
        String code = verificationCodes.generate();
        Instant expiresAt = clock.instant().plus(LIFETIME);
        String hash = verificationCodes.hash(code);
        if (codes.replaceCode(userId.value(), hash, expiresAt, clock.instant()) == 0) {
            codes.save(EmailVerificationCode.issue(userId.value(), hash, expiresAt));
        }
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
     * @throws DomainException {@code USER_EMAIL_ALREADY_VERIFIED} (409)
     */
    @Transactional
    public IssuedCode request(UserId userId) {
        var user = users.findById(userId.value()).orElseThrow(() -> new DomainException(UserErrorCode.USER_NOT_FOUND));
        if (user.isEmailVerified()) {
            throw new DomainException(UserErrorCode.USER_EMAIL_ALREADY_VERIFIED);
        }
        IssuedCode code = issue(userId);
        events.publishEvent(
                new EmailVerificationRequestedEvent(userId, user.getEmail(), code.code(), code.expiresAt()));
        return code;
    }

    /**
     * Checks the code a User typed. An email that is already verified needs no proof, so anything passes. Otherwise a
     * guess is counted first, atomically; when none is left the code is {@code EXPIRED}. A right guess verifies the
     * email and deletes the code.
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
        if (stored.isEmpty() || !verificationCodes.matches(typed, stored.get().getCodeHash())) {
            return Check.WRONG;
        }
        codes.deleteByUserId(userId.value());
        users.markEmailVerified(userId.value(), now);
        adminBootstrap.grantIfListed(userId);
        return Check.VERIFIED;
    }
}
