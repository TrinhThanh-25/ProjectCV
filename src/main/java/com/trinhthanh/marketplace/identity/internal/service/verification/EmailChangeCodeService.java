package com.trinhthanh.marketplace.identity.internal.service.verification;

import com.trinhthanh.marketplace.identity.EmailChangeRequestedEvent;
import com.trinhthanh.marketplace.identity.UserEmailChangedEvent;
import com.trinhthanh.marketplace.identity.UserId;
import com.trinhthanh.marketplace.identity.internal.entity.EmailChangeCode;
import com.trinhthanh.marketplace.identity.internal.entity.User;
import com.trinhthanh.marketplace.identity.internal.repository.EmailChangeCodeRepository;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
import com.trinhthanh.marketplace.identity.internal.service.UuidV7;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The writes of an Email change, each one transaction: store a Pending email with its code, and check a typed code.
 * Checking returns what happened instead of throwing, so the guess it counted is kept (see {@link EmailChangeService}).
 */
@Slf4j
@Service
public class EmailChangeCodeService {

    /** What came of checking a typed code. */
    public enum Check {
        SWITCHED,
        WRONG,
        EXPIRED
    }

    private final EmailChangeCodeRepository codes;
    private final UserRepository users;
    private final VerificationCodes verificationCodes;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public EmailChangeCodeService(
            EmailChangeCodeRepository codes,
            UserRepository users,
            VerificationCodes verificationCodes,
            ApplicationEventPublisher events,
            Clock clock) {
        this.codes = codes;
        this.users = users;
        this.verificationCodes = verificationCodes;
        this.events = events;
        this.clock = clock;
    }

    /** Stores the caller's one Pending email row, replacing the last, and publishes the code for sending. */
    @Transactional
    public void issue(UserId userId, String pendingEmail) {
        String code = verificationCodes.generate();
        Instant now = clock.instant();
        Instant expiresAt = now.plus(VerificationCodeService.LIFETIME);
        codes.upsert(UuidV7.at(now), userId.value(), pendingEmail, verificationCodes.hash(code), expiresAt, now);
        events.publishEvent(new EmailChangeRequestedEvent(userId, pendingEmail, code, expiresAt));
    }

    /**
     * Checks the code a User typed. A guess is counted first, atomically; when none is left the code is
     * {@code EXPIRED}, and so is a wrong guess that used the last one. A right guess switches the email in this
     * transaction. If the address was taken meanwhile the unique key throws, and the caller handles it.
     */
    @Transactional
    public Check check(UserId userId, String typed) {
        Instant now = clock.instant();
        Optional<EmailChangeCode> seen = codes.findByUserId(userId.value());
        if (seen.isEmpty()) {
            return Check.EXPIRED;
        }
        String seenPending = seen.get().getPendingEmail();
        boolean seenMatches = verificationCodes.matches(typed, seen.get().getCodeHash());
        if (codes.claimAttempt(userId.value(), VerificationCodeService.MAX_ATTEMPTS, now) == 0) {
            // Another proof may have switched the email while this one waited on the row. This one counts as done only
            // if
            // the code it typed was the right one for the row it saw.
            return seenMatches && alreadySwitchedTo(userId, seenPending) ? Check.SWITCHED : Check.EXPIRED;
        }
        Optional<EmailChangeCode> stored = codes.findByUserId(userId.value());
        if (stored.isEmpty()) {
            return seenMatches && alreadySwitchedTo(userId, seenPending) ? Check.SWITCHED : Check.EXPIRED;
        }
        EmailChangeCode row = stored.get();
        if (!verificationCodes.matches(typed, row.getCodeHash())) {
            return row.getAttempts() >= VerificationCodeService.MAX_ATTEMPTS ? Check.EXPIRED : Check.WRONG;
        }
        if (codes.deleteIfUnexpired(row.getId(), now) == 0) {
            // Another proof of this code won between the guess and here. It switched the email if the User has it now.
            return alreadySwitchedTo(userId, row.getPendingEmail()) ? Check.SWITCHED : Check.EXPIRED;
        }
        User user = users.findById(userId.value()).orElseThrow();
        String oldEmail = user.getEmail();
        users.updateEmailVerified(userId.value(), row.getPendingEmail(), now);
        events.publishEvent(new UserEmailChangedEvent(userId, oldEmail, row.getPendingEmail(), now));
        log.info("Email changed for user {}", userId.value());
        return Check.SWITCHED;
    }

    /** Whether the User's email is {@code address} now, which means a proof of that Pending email already went through. */
    private boolean alreadySwitchedTo(UserId userId, String address) {
        return users.findById(userId.value())
                .filter(user -> user.getEmail().equals(address))
                .isPresent();
    }

    /**
     * Drops the User's Pending email row. In the caller's transaction when there is one (a Password reset and a
     * Suspension clear it with their own update); otherwise in one of its own (after a switch that rolled back).
     */
    @Transactional
    public void discard(UserId userId) {
        codes.deleteByUserId(userId.value());
    }

    /** Deletes one batch of Pending email rows that expired before {@code cutoff}. Returns how many went. */
    @Transactional
    public int deleteExpiredBatch(Instant cutoff, int batchSize) {
        return codes.deleteExpiredBatch(cutoff, batchSize);
    }

    /** The caller's Pending email, or empty when there is none or it has expired. */
    @Transactional(readOnly = true)
    public Optional<String> pendingEmail(UserId userId) {
        return codes.findLivePendingEmail(userId.value(), clock.instant());
    }
}
