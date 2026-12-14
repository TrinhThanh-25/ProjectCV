package com.trinhthanh.marketplace.identity.internal.service.auth;

import com.trinhthanh.marketplace.identity.api.Role;
import com.trinhthanh.marketplace.identity.event.EmailVerificationRequestedEvent;
import com.trinhthanh.marketplace.identity.event.UserRegisteredEvent;
import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.id.SessionId;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.internal.entity.User;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
import com.trinhthanh.marketplace.identity.internal.service.session.IssuedTokens;
import com.trinhthanh.marketplace.identity.internal.service.session.SessionService;
import com.trinhthanh.marketplace.identity.internal.service.verification.VerificationCodeService;
import com.trinhthanh.marketplace.identity.internal.service.verification.VerificationSendLimits;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.time.Clock;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The writes of an account, each one transaction: create it, sign it in, change its password. */
@Service
public class AccountService {

    private final UserRepository users;
    private final SessionService sessions;
    private final VerificationCodeService verificationCodes;
    private final VerificationSendLimits sendLimits;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public AccountService(
            UserRepository users,
            SessionService sessions,
            VerificationCodeService verificationCodes,
            VerificationSendLimits sendLimits,
            ApplicationEventPublisher events,
            Clock clock) {
        this.users = users;
        this.sessions = sessions;
        this.verificationCodes = verificationCodes;
        this.sendLimits = sendLimits;
        this.events = events;
        this.clock = clock;
    }

    /**
     * Creates the account as a BUYER, opens its first Session, and publishes {@link UserRegisteredEvent} and
     * {@link EmailVerificationRequestedEvent} with the first Verification code.
     */
    @Transactional
    public IssuedTokens register(String email, String passwordHash, String displayName, @Nullable String userAgent) {
        if (users.existsByEmail(email)) {
            throw emailTaken();
        }
        User user = users.saveAndFlush(User.register(email, passwordHash, displayName));
        UserId userId = new UserId(user.getId());
        IssuedTokens tokens = sessions.open(userId, user.roles(), userAgent);
        events.publishEvent(new UserRegisteredEvent(userId, email, displayName, user.getCreatedAt()));
        sendLimits.checkUser(userId);
        verificationCodes.send(userId, email);
        return tokens;
    }

    /**
     * A correct password: clears the failure count and opens a Session. {@code checkedHash} is the hash the password
     * was checked against; if it is no longer the User's, the password was removed or replaced since, and the login is
     * refused as invalid credentials. The row lock keeps an unverified takeover from committing between the check and
     * the new Session, which its revocation would then miss.
     */
    @Transactional
    public IssuedTokens signIn(UserId userId, String checkedHash, Set<Role> roles, @Nullable String userAgent) {
        if (users.lockIfPasswordHashIs(userId.value(), checkedHash).isEmpty()) {
            // The password changed after the caller's check.
            throw AuthService.invalidCredentials();
        }
        users.resetFailedLogins(userId.value(), clock.instant());
        return sessions.open(userId, roles, userAgent);
    }

    /**
     * Sets the new password, clears the failure count and signs every other Session out. {@code checkedHash} is the
     * hash the current password was checked against; if it is no longer the User's, the current password the caller
     * gave is not current any more, and nothing is written.
     *
     * @throws DomainException {@code IDENTITY_CURRENT_PASSWORD_INCORRECT} if the password changed since it was checked.
     */
    @Transactional
    public void changePassword(UserId userId, String checkedHash, String newPasswordHash, SessionId keep) {
        if (users.lockIfPasswordHashIs(userId.value(), checkedHash).isEmpty()) {
            throw new DomainException(IdentityErrorCode.IDENTITY_CURRENT_PASSWORD_INCORRECT);
        }
        users.updatePasswordHash(userId.value(), newPasswordHash, clock.instant());
        users.resetFailedLogins(userId.value(), clock.instant());
        sessions.revokeAllExcept(userId, keep);
    }

    static DomainException emailTaken() {
        return new DomainException(IdentityErrorCode.IDENTITY_EMAIL_TAKEN);
    }
}
