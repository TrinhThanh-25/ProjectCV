package com.trinhthanh.marketplace.user.internal.service.auth;

import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shared.id.SessionId;
import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.shared.security.Role;
import com.trinhthanh.marketplace.user.EmailVerificationRequestedEvent;
import com.trinhthanh.marketplace.user.UserErrorCode;
import com.trinhthanh.marketplace.user.UserRegisteredEvent;
import com.trinhthanh.marketplace.user.internal.entity.User;
import com.trinhthanh.marketplace.user.internal.repository.UserRepository;
import com.trinhthanh.marketplace.user.internal.service.session.IssuedTokens;
import com.trinhthanh.marketplace.user.internal.service.session.SessionService;
import com.trinhthanh.marketplace.user.internal.service.verification.VerificationCodeService;
import com.trinhthanh.marketplace.user.internal.service.verification.VerificationSendLimits;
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

    /** A correct password: opens a Session, and clears the failure count. */
    @Transactional
    public IssuedTokens signIn(UserId userId, Set<Role> roles, @Nullable String userAgent) {
        users.resetFailedLogins(userId.value(), clock.instant());
        return sessions.open(userId, roles, userAgent);
    }

    /** Sets the new password, clears the failure count and signs every other Session out. */
    @Transactional
    public void changePassword(UserId userId, String newPasswordHash, SessionId keep) {
        users.updatePasswordHashIfActive(userId.value(), newPasswordHash, clock.instant());
        users.resetFailedLogins(userId.value(), clock.instant());
        sessions.revokeAllExcept(userId, keep);
    }

    static DomainException emailTaken() {
        return new DomainException(UserErrorCode.USER_EMAIL_TAKEN);
    }
}
