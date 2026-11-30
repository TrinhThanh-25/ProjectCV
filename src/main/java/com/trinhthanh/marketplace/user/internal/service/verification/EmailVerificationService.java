package com.trinhthanh.marketplace.user.internal.service.verification;

import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.user.UserErrorCode;
import org.springframework.stereotype.Service;

/**
 * Email verification as the caller sees it. Not transactional on purpose: a wrong code throws, and the guess it counted
 * toward the 5 that burn the code must be kept. The transaction is in {@link VerificationCodeService}.
 */
@Service
public class EmailVerificationService {

    private final VerificationCodeService codes;

    public EmailVerificationService(VerificationCodeService codes) {
        this.codes = codes;
    }

    /** Verifies the User's email with the code they typed. Verifying an email that is already verified succeeds. */
    public void verify(UserId userId, String code) {
        switch (codes.check(userId, code)) {
            case VERIFIED -> {}
            case WRONG -> throw new DomainException(UserErrorCode.USER_VERIFICATION_CODE_INVALID);
            case EXPIRED -> throw new DomainException(UserErrorCode.USER_VERIFICATION_CODE_EXPIRED);
        }
    }
}
