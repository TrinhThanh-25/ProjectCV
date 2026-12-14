package com.trinhthanh.marketplace.identity.internal.service.auth;

import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.id.SessionId;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.internal.entity.User;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
import com.trinhthanh.marketplace.shared.error.DomainException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Change password. Not transactional, for the same reason as {@link AuthService}: a wrong current password throws, and
 * the failed attempt it counts toward the lockout must be kept.
 */
@Service
public class PasswordService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttemptService attempts;
    private final AccountService accounts;

    public PasswordService(
            UserRepository users,
            PasswordEncoder passwordEncoder,
            LoginAttemptService attempts,
            AccountService accounts) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.attempts = attempts;
        this.accounts = accounts;
    }

    /** Needs the current password. Signs every other Session out and keeps {@code current}. */
    public void change(UserId userId, SessionId current, String currentPassword, String newPassword) {
        User user = users.findById(userId.value()).orElseThrow(AuthService::invalidCredentials);
        String hash = user.getPasswordHash();
        if (hash == null) {
            throw new DomainException(IdentityErrorCode.IDENTITY_PASSWORD_NOT_SET);
        }
        attempts.ensureNotLocked(user);
        if (!passwordEncoder.matches(currentPassword, hash)) {
            attempts.recordFailure(user.getId());
            throw new DomainException(IdentityErrorCode.IDENTITY_CURRENT_PASSWORD_INCORRECT);
        }
        AuthService.ensureNotSuspended(user);
        accounts.changePassword(userId, hash, passwordEncoder.encode(newPassword), current);
    }
}
