package com.trinhthanh.marketplace.identity.internal.service.google;

import com.trinhthanh.marketplace.identity.api.Role;
import com.trinhthanh.marketplace.identity.event.UserRegisteredEvent;
import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.internal.entity.GoogleAccount;
import com.trinhthanh.marketplace.identity.internal.entity.User;
import com.trinhthanh.marketplace.identity.internal.repository.GoogleAccountRepository;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
import com.trinhthanh.marketplace.identity.internal.service.auth.AuthService;
import com.trinhthanh.marketplace.identity.internal.service.session.IssuedTokens;
import com.trinhthanh.marketplace.identity.internal.service.session.SessionService;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The writes of Google sign-in, each one transaction: recognise a Linked Google account, link one to the User of the same email, or create a User with one. */
@Service
public class GoogleAccountService {

    private final UserRepository users;
    private final GoogleAccountRepository googleAccounts;
    private final SessionService sessions;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public GoogleAccountService(
            UserRepository users,
            GoogleAccountRepository googleAccounts,
            SessionService sessions,
            ApplicationEventPublisher events,
            Clock clock) {
        this.users = users;
        this.googleAccounts = googleAccounts;
        this.sessions = sessions;
        this.events = events;
        this.clock = clock;
    }

    /**
     * Signs in the User linked to {@code googleSub}, or creates one. A known {@code googleSub} is matched on the sub
     * alone: neither Google's email nor ours is compared. Opening a Session does not touch the Login lockout, because
     * the lockout blocks only what checks a password. {@code email} must already be normalised.
     */
    @Transactional
    public IssuedTokens signIn(String googleSub, String email, String displayName, @Nullable String userAgent) {
        Optional<GoogleAccount> linked = googleAccounts.findByGoogleSub(googleSub);
        if (linked.isPresent()) {
            User user = users.findWithRolesById(linked.get().getUserId()).orElseThrow();
            AuthService.ensureNotSuspended(user);
            AuthService.lockActive(users, user.getId());
            return sessions.open(new UserId(user.getId()), user.roles(), userAgent);
        }
        Optional<User> sameEmail = users.findByEmail(email);
        if (sameEmail.isPresent()) {
            return linkExisting(sameEmail.get(), googleSub, userAgent);
        }
        User user = users.saveAndFlush(User.registerWithGoogle(email, displayName, clock.instant()));
        googleAccounts.saveAndFlush(GoogleAccount.link(user.getId(), googleSub));
        UserId userId = new UserId(user.getId());
        IssuedTokens tokens = sessions.open(userId, user.roles(), userAgent);
        events.publishEvent(new UserRegisteredEvent(userId, email, displayName, user.getCreatedAt()));
        return tokens;
    }

    /**
     * Links the Google account to the User who owns the email, and signs them in. If the User never verified that
     * email, the Google sign-in proves who owns the inbox, so whatever the first registrant set up is removed first:
     * the password, the Login lockout and every Session. All of it commits with the link, or none of it does.
     *
     * <p>The User's row is locked first, and only while the User is active, so a password login, password change, Email verification or Password reset
     * of the same User runs entirely before or after this. Whether the email was unverified is decided by the row
     * count of {@code markEmailVerified}, not by the User loaded earlier: an Email verification that committed in
     * between keeps the password (concurrency.md#conditional-updates).
     */
    private IssuedTokens linkExisting(User user, String googleSub, @Nullable String userAgent) {
        AuthService.ensureNotSuspended(user);
        UUID id = user.getId();
        AuthService.lockActive(users, id);
        UserId userId = new UserId(id);
        Set<Role> roles = user.roles();
        Optional<GoogleAccount> existing = googleAccounts.findByUserId(id);
        if (existing.isPresent()) {
            if (existing.get().getGoogleSub().equals(googleSub)) {
                // A parallel sign-in with this same Google account linked it after our lookup by sub: we are a
                // returning User, not a conflict.
                return sessions.open(userId, roles, userAgent);
            }
            throw accountConflict();
        }
        Instant now = clock.instant();
        if (users.markEmailVerified(id, now) == 1) {
            users.clearPasswordHash(id, now);
            users.resetFailedLogins(id, now);
            sessions.revokeAll(userId);
        }
        googleAccounts.saveAndFlush(GoogleAccount.link(id, googleSub));
        return sessions.open(userId, roles, userAgent);
    }

    static DomainException accountConflict() {
        return new DomainException(IdentityErrorCode.IDENTITY_GOOGLE_ACCOUNT_CONFLICT);
    }
}
