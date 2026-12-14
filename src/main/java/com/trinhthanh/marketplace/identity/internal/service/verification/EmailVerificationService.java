package com.trinhthanh.marketplace.identity.internal.service.verification;

import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.time.Instant;
import org.springframework.stereotype.Service;

/**
 * Email verification as the caller sees it. Not transactional on purpose: a wrong code throws, and the guess it counted
 * toward the 5 that burn the code must be kept. The transaction is in {@link VerificationCodeService}.
 */
@Service
public class EmailVerificationService {

    private final VerificationCodeService codes;
    private final VerificationSendLimits sendLimits;

    public EmailVerificationService(VerificationCodeService codes, VerificationSendLimits sendLimits) {
        this.codes = codes;
        this.sendLimits = sendLimits;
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
    public void verify(UserId userId, String code) {
        switch (codes.check(userId, code)) {
            case VERIFIED -> {}
            case WRONG -> throw new DomainException(IdentityErrorCode.IDENTITY_VERIFICATION_CODE_INVALID);
            case EXPIRED -> throw new DomainException(IdentityErrorCode.IDENTITY_VERIFICATION_CODE_EXPIRED);
        }
    }
}
