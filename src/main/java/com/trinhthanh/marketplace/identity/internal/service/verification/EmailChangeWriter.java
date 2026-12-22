package com.trinhthanh.marketplace.identity.internal.service.verification;

import com.trinhthanh.marketplace.identity.event.EmailChangeRequestedEvent;
import com.trinhthanh.marketplace.identity.event.UserEmailChangedEvent;
import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.internal.entity.EmailChangeCode;
import com.trinhthanh.marketplace.identity.internal.entity.User;
import com.trinhthanh.marketplace.identity.internal.repository.EmailChangeCodeRepository;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
import com.trinhthanh.marketplace.identity.internal.service.UserLocks;
import com.trinhthanh.marketplace.identity.internal.service.UuidV7;
import com.trinhthanh.marketplace.identity.internal.service.admin.AdminBootstrapService;
import com.trinhthanh.marketplace.platform.api.IdempotencyApi;
import com.trinhthanh.marketplace.platform.api.IdempotentRequest;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * The writes of an Email change, each one transaction: store a Pending email with its code, and check a typed code.
 * Checking returns what happened instead of throwing, so the guess it counted is kept (see {@link EmailChangeService}).
 */
@Service
public class EmailChangeWriter {

    /** What came of checking a typed code. */
    public enum Check {
        SWITCHED,
        WRONG,
        EXPIRED
    }

    private final EmailChangeCodeRepository codes;
    private final UserRepository users;
    private final UserLocks locks;
    private final VerificationCodes verificationCodes;
    private final AdminBootstrapService adminBootstrap;
    private final ApplicationEventPublisher events;
    private final IdempotencyApi idempotency;
    private final Clock clock;

    public EmailChangeWriter(
            EmailChangeCodeRepository codes,
            UserRepository users,
            UserLocks locks,
            VerificationCodes verificationCodes,
            AdminBootstrapService adminBootstrap,
            ApplicationEventPublisher events,
            IdempotencyApi idempotency,
            Clock clock) {
        this.codes = codes;
        this.users = users;
        this.locks = locks;
        this.verificationCodes = verificationCodes;
        this.adminBootstrap = adminBootstrap;
        this.events = events;
        this.idempotency = idempotency;
        this.clock = clock;
    }

    /**
     * The Pending email's address was taken before the proof switched to it. The switch rolled back. Carries the row the
     * proof read, so the cleanup deletes that row and not a newer issuance of the same User.
     */
    public static class PendingEmailTakenException extends RuntimeException {

        private final UUID rowId;
        private final String codeHash;

        PendingEmailTakenException(UUID rowId, String codeHash, Throwable cause) {
            super("The Pending email is taken", cause);
            this.rowId = rowId;
            this.codeHash = codeHash;
        }

        public String codeHash() {
            return codeHash;
        }

        public UUID rowId() {
            return rowId;
        }
    }

    /**
     * With a {@code key}, a retry answers the first outcome and stores nothing again: the key is claimed in this
     * transaction, so a refusal rolls it back with the row. The key is taken here, after the caller's password check,
     * so no transaction is open during BCrypt (concurrency.md#idempotent-requests).
     *
     * <p>Stores the caller's one Pending email row, replacing the last, and publishes the code for sending.
     * {@code checkedHash} is the hash the current password was checked against, with no lock held. The row is written
     * first, because a proof takes the code row before the User row (concurrency.md#locking-rule); then the User row is
     * locked and the write stands only if that hash is still the User's and the User is active. A password change, a
     * Reset or a Google takeover that committed meanwhile makes this refuse, and the refusal rolls the row back.
     */
    @Transactional
    public void issue(UserId userId, String checkedHash, String pendingEmail, @Nullable IdempotentRequest key) {
        if (key == null) {
            write(userId, checkedHash, pendingEmail);
            return;
        }
        idempotency.execute(IdempotencyApi.scope(userId.value(), "email-change"), key, Boolean.class, () -> {
            write(userId, checkedHash, pendingEmail);
            return true;
        });
    }

    private void write(UserId userId, String checkedHash, String pendingEmail) {
        String code = verificationCodes.generate();
        Instant now = clock.instant();
        Instant expiresAt = now.plus(VerificationCodeService.LIFETIME);
        codes.upsert(UuidV7.at(now), userId.value(), pendingEmail, verificationCodes.hash(code), expiresAt, now);
        if (!locks.lock(userId.value()).requireActive().passwordHashIs(checkedHash)) {
            throw new DomainException(IdentityErrorCode.IDENTITY_CURRENT_PASSWORD_INCORRECT);
        }
        events.publishEvent(new EmailChangeRequestedEvent(userId, pendingEmail, code, expiresAt));
    }

    /**
     * Checks the code a User typed. A guess is counted first, atomically; when none is left the code is
     * {@code EXPIRED}, and so is a wrong guess that used the last one. A right guess switches the email in this
     * transaction. If the address was taken meanwhile the unique key throws, and the caller handles it.
     */
    @Transactional
    public Check check(UserId userId, String typed, @Nullable IdempotentRequest key) {
        if (key == null) {
            return check(userId, typed);
        }
        // Stores the outcome only, never the code. A taken address throws, which rolls the key back with the switch.
        return idempotency.execute(
                IdempotencyApi.scope(userId.value(), "email-change-proof"),
                key,
                Check.class,
                () -> check(userId, typed));
    }

    private Check check(UserId userId, String typed) {
        Instant now = clock.instant();
        Optional<EmailChangeCode> seen = codes.findByUserId(userId.value());
        if (seen.isEmpty()) {
            return Check.EXPIRED;
        }
        String seenPending = seen.get().getPendingEmail();
        boolean seenMatches = verificationCodes.matches(typed, seen.get().getCodeHash());
        if (codes.claimAttempt(userId.value(), VerificationCodeService.MAX_ATTEMPTS, now) == 0) {
            // Another proof may have switched the email while this one waited on the row. This one counts as done only
            // if the code it typed was the right one for the row it saw.
            return switchedOrExpired(seenMatches, userId, seenPending);
        }
        Optional<EmailChangeCode> stored = codes.findByUserId(userId.value());
        if (stored.isEmpty()) {
            return switchedOrExpired(seenMatches, userId, seenPending);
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
        try {
            users.updateEmailVerified(userId.value(), row.getPendingEmail(), now);
        } catch (DataIntegrityViolationException e) {
            throw new PendingEmailTakenException(row.getId(), row.getCodeHash(), e);
        }
        adminBootstrap.grantIfListed(userId);
        events.publishEvent(new UserEmailChangedEvent(userId, oldEmail, row.getPendingEmail(), now));
        return Check.SWITCHED;
    }

    private Check switchedOrExpired(boolean typedRightCode, UserId userId, String pendingEmail) {
        return typedRightCode && alreadySwitchedTo(userId, pendingEmail) ? Check.SWITCHED : Check.EXPIRED;
    }

    /** Whether the User's email is {@code address} now, which means a proof of that Pending email already went through. */
    private boolean alreadySwitchedTo(UserId userId, String address) {
        return users.findById(userId.value())
                .filter(user -> user.getEmail().equals(address))
                .isPresent();
    }

    /** What {@link #discard} deletes: all of a User's Pending email rows, or exactly one row. */
    public record Target(
            @Nullable UserId user,
            @Nullable UUID row,
            @Nullable String codeHash) {

        public static Target ofUser(UserId user) {
            return new Target(user, null, null);
        }

        /** Exactly this row with this code, so a newer issuance of the same User stays. */
        public static Target ofIssued(UUID row, String codeHash) {
            return new Target(null, row, codeHash);
        }
    }

    /**
     * Drops a Pending email row. In the caller's transaction when there is one (a Password reset and a takeover clear
     * it with their own update); otherwise in one of its own (after a switch that rolled back).
     */
    @Transactional
    public void discard(Target target) {
        UUID row = target.row();
        String codeHash = target.codeHash();
        UserId user = target.user();
        if (row != null && codeHash != null) {
            codes.deleteIssued(row, codeHash);
        } else if (user != null) {
            codes.deleteByUserId(user.value());
        }
    }

    /**
     * Locks the User's Pending email row, if any. Call it before locking the User row in a write that may discard the
     * row, so that write takes the two in the order a proof does (concurrency.md#locking-rule).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockPending(UserId userId) {
        codes.lockByUserId(userId.value());
    }

    /** Deletes one batch of Pending email rows that expired before {@code cutoff}. Returns how many went. */
    @Transactional
    public int deleteExpiredBatch(Instant cutoff, int batchSize) {
        return codes.deleteExpiredBatch(cutoff, batchSize);
    }
}
