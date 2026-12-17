package com.trinhthanh.marketplace.identity.internal.service.verification;

import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.internal.service.verification.VerificationCodeService.Check;
import com.trinhthanh.marketplace.platform.api.IdempotencyApi;
import com.trinhthanh.marketplace.platform.api.IdempotentRequest;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.time.Instant;
import java.util.Objects;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Email verification as the caller sees it. Not transactional on purpose: a wrong code throws, and the guess it counted
 * toward the 5 that burn the code must be kept. The transaction is in {@link VerificationCodeService}.
 */
@Service
public class EmailVerificationService {

    private final VerificationCodeService codes;
    private final VerificationSendLimits sendLimits;
    private final IdempotencyApi idempotency;
    private final TransactionTemplate tx;

    public EmailVerificationService(
            VerificationCodeService codes,
            VerificationSendLimits sendLimits,
            IdempotencyApi idempotency,
            TransactionTemplate tx) {
        this.codes = codes;
        this.sendLimits = sendLimits;
        this.idempotency = idempotency;
        this.tx = tx;
    }

    /**
     * With a key, a retry returns the first result and changes nothing: no second code, no second email, no second
     * counted guess. The result stored is the expiry only, never the code.
     */
    public Instant requestCode(UserId userId, String clientIp, @Nullable IdempotentRequest key) {
        if (key == null) {
            return requestCode(userId, clientIp);
        }
        return once(userId, "email-verification/code", key, Instant.class, () -> requestCode(userId, clientIp));
    }

    private <T> T once(UserId userId, String operation, IdempotentRequest key, Class<T> type, Supplier<T> work) {
        return Objects.requireNonNull(tx.execute(
                status -> idempotency.execute(IdempotencyApi.scope(userId.value(), operation), key, type, work)));
    }

    /**
     * Sends the User a new Verification code, replacing the last one, and returns when it expires. Asking when already
     * verified is a 409 and costs no allowance.
     */
    public Instant requestCode(UserId userId, String clientIp) {
        if (codes.isVerified(userId)) {
            throw new DomainException(IdentityErrorCode.IDENTITY_EMAIL_ALREADY_VERIFIED);
        }
        sendLimits.checkIp(clientIp);
        sendLimits.checkUser(userId);
        return codes.request(userId).expiresAt();
    }

    /** Verifies the User's email with the code they typed. Verifying an email that is already verified succeeds. */
    public void verify(UserId userId, String code, @Nullable IdempotentRequest key) {
        // The outcome is stored, wrong or not: a retry of a wrong guess gets the same answer and counts no second
        // guess.
        Check outcome = key == null
                ? codes.check(userId, code)
                : once(userId, "email-verification", key, Check.class, () -> codes.check(userId, code));
        switch (outcome) {
            case VERIFIED -> {}
            case WRONG -> throw new DomainException(IdentityErrorCode.IDENTITY_VERIFICATION_CODE_INVALID);
            case EXPIRED -> throw new DomainException(IdentityErrorCode.IDENTITY_VERIFICATION_CODE_EXPIRED);
        }
    }
}
