package com.trinhthanh.marketplace.identity.internal.service.verification;

import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.internal.entity.User;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
import com.trinhthanh.marketplace.identity.internal.service.auth.LoginAttemptService;
import com.trinhthanh.marketplace.platform.api.IdempotentRequest;
import com.trinhthanh.marketplace.shared.error.DomainException;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Email change as the caller sees it. Not transactional on purpose: a wrong password or a wrong code throws, and the
 * failed attempt it counted must be kept. The transactions are in {@link EmailChangeWriter}.
 */
@Slf4j
@Service
public class EmailChangeService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttemptService attempts;
    private final EmailChangeWriter codes;
    private final VerificationSendLimits sendLimits;

    public EmailChangeService(
            UserRepository users,
            PasswordEncoder passwordEncoder,
            LoginAttemptService attempts,
            EmailChangeWriter codes,
            VerificationSendLimits sendLimits) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.attempts = attempts;
        this.codes = codes;
        this.sendLimits = sendLimits;
    }

    /**
     * Starts an Email change to {@code newEmail}, already trimmed and lower-cased: it becomes the Pending email and a
     * code goes to it. The old address keeps working. The send limits come first and are the ones Email verification
     * uses, so a start and a code request draw on the same allowance.
     */
    public void start(
            UserId userId, String newEmail, String currentPassword, String clientIp, @Nullable IdempotentRequest key) {
        sendLimits.checkIp(clientIp);
        sendLimits.checkUser(userId);
        User user = users.findById(userId.value())
                .orElseThrow(() -> new DomainException(IdentityErrorCode.IDENTITY_USER_NOT_FOUND));
        String hash = user.getPasswordHash();
        if (hash == null) {
            throw new DomainException(IdentityErrorCode.IDENTITY_PASSWORD_NOT_SET);
        }
        attempts.ensureNotLocked(user);
        if (!passwordEncoder.matches(currentPassword, hash)) {
            attempts.recordFailure(user.getId());
            throw new DomainException(IdentityErrorCode.IDENTITY_CURRENT_PASSWORD_INCORRECT);
        }
        user.requireNotSuspended();
        if (newEmail.equals(user.getEmail())) {
            throw new DomainException(IdentityErrorCode.IDENTITY_EMAIL_UNCHANGED);
        }
        if (users.existsByEmail(newEmail)) {
            throw new DomainException(IdentityErrorCode.IDENTITY_EMAIL_TAKEN);
        }
        codes.issue(userId, hash, newEmail, key);
    }

    /** Proves the code. The email switches to the Pending email, which counts as Email verification. */
    public void prove(UserId userId, String code, @Nullable IdempotentRequest key) {
        EmailChangeWriter.Check result;
        try {
            result = codes.check(userId, code, key);
        } catch (EmailChangeWriter.PendingEmailTakenException e) {
            // The address was taken since the start: the switch rolled back, so that Pending email is useless. Only
            // that row goes: a newer start of this User may have stored another since.
            codes.discard(EmailChangeWriter.Target.ofIssued(e.rowId(), e.codeHash()));
            log.info("Email change proof for user {}: outcome=taken", userId.value());
            throw new DomainException(IdentityErrorCode.IDENTITY_EMAIL_TAKEN);
        }
        switch (result) {
            case SWITCHED -> log.info("Email change proof for user {}: outcome=switched", userId.value());
            case WRONG -> {
                log.info("Email change proof for user {}: outcome=wrong", userId.value());
                throw new DomainException(IdentityErrorCode.IDENTITY_VERIFICATION_CODE_INVALID);
            }
            case EXPIRED -> {
                log.info("Email change proof for user {}: outcome=expired", userId.value());
                throw new DomainException(IdentityErrorCode.IDENTITY_VERIFICATION_CODE_EXPIRED);
            }
        }
    }
}
