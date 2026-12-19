package com.trinhthanh.marketplace.identity.internal.service.google;

import com.trinhthanh.marketplace.identity.api.Role;
import com.trinhthanh.marketplace.identity.event.UserRegisteredEvent;
import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.internal.entity.GoogleAccount;
import com.trinhthanh.marketplace.identity.internal.entity.User;
import com.trinhthanh.marketplace.identity.internal.repository.GoogleAccountRepository;
import com.trinhthanh.marketplace.identity.internal.repository.PasswordResetTokenRepository;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
import com.trinhthanh.marketplace.identity.internal.service.LockedUser;
import com.trinhthanh.marketplace.identity.internal.service.UserLocks;
import com.trinhthanh.marketplace.identity.internal.service.admin.AdminBootstrapService;
import com.trinhthanh.marketplace.identity.internal.service.auth.AuthService;
import com.trinhthanh.marketplace.identity.internal.service.session.IssuedTokens;
import com.trinhthanh.marketplace.identity.internal.service.session.SessionService;
import com.trinhthanh.marketplace.identity.internal.service.verification.EmailChangeWriter;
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
    private final UserLocks locks;
    private final PasswordResetTokenRepository resetTokens;
    private final EmailChangeWriter emailChangeCodes;
    private final SessionService sessions;
    private final AdminBootstrapService adminBootstrap;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public GoogleAccountService(
            UserRepository users,
            GoogleAccountRepository googleAccounts,
            UserLocks locks,
            PasswordResetTokenRepository resetTokens,
            EmailChangeWriter emailChangeCodes,
            SessionService sessions,
            AdminBootstrapService adminBootstrap,
            ApplicationEventPublisher events,
            Clock clock) {
        this.users = users;
        this.googleAccounts = googleAccounts;
        this.locks = locks;
        this.resetTokens = resetTokens;
        this.emailChangeCodes = emailChangeCodes;
        this.sessions = sessions;
        this.adminBootstrap = adminBootstrap;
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
        // The email owner is looked up before any lock, so it can move while we wait for the lock: look again.
        for (int attempt = 0; sameEmail.isPresent() && attempt < 3; attempt++) {
            Optional<IssuedTokens> tokens = linkExisting(sameEmail.get(), email, googleSub, userAgent);
            if (tokens.isPresent()) {
                return tokens.get();
            }
            sameEmail = users.findByEmail(email);
        }
        if (sameEmail.isPresent()) {
            throw accountConflict();
        }
        User user = users.saveAndFlush(User.registerWithGoogle(email, displayName, clock.instant()));
        googleAccounts.saveAndFlush(GoogleAccount.link(user.getId(), googleSub));
        UserId userId = new UserId(user.getId());
        IssuedTokens tokens = sessions.open(userId, grantedRoles(userId), userAgent);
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
    private Optional<IssuedTokens> linkExisting(User user, String email, String googleSub, @Nullable String userAgent) {
        AuthService.ensureNotSuspended(user);
        UUID id = user.getId();
        // The User row first, and the decision on the locked row (concurrency.md#locking-rule). Empty when the email
        // moved to another address meanwhile: this User no longer owns it, so nothing is linked to them.
        // The Reset token and Pending email rows first: a submit and a proof take them before the User row, and a
        // takeover may delete them.
        resetTokens.lockByUserId(id);
        emailChangeCodes.lockPending(new UserId(id));
        LockedUser locked = locks.lock(id).requireActive();
        if (!locked.email().equals(email)) {
            return Optional.empty();
        }
        UserId userId = new UserId(id);
        Set<Role> roles = user.roles();
        Optional<GoogleAccount> existing = googleAccounts.findByUserId(id);
        if (existing.isPresent()) {
            if (existing.get().getGoogleSub().equals(googleSub)) {
                // A parallel sign-in with this same Google account linked it after our lookup by sub: we are a
                // returning User, not a conflict.
                return Optional.of(sessions.open(userId, roles, userAgent));
            }
            throw accountConflict();
        }
        Instant now = clock.instant();
        if (users.markEmailVerified(id, now) == 1) {
            users.clearPasswordHash(id, now);
            users.resetFailedLogins(id, now);
            // What the first registrant set up with the account goes too: an open Reset link and a Pending email,
            // which would let them move the account to their own address after the takeover.
            resetTokens.deleteByUserId(id);
            emailChangeCodes.discard(EmailChangeWriter.Target.ofUser(userId));
            sessions.revokeAll(userId);
        }
        googleAccounts.saveAndFlush(GoogleAccount.link(id, googleSub));
        return Optional.of(sessions.open(userId, grantedRoles(userId), userAgent));
    }

    /** The email is verified by now, so a listed one becomes an Admin (ADM-19); the Session gets the roles after it. */
    private Set<Role> grantedRoles(UserId userId) {
        adminBootstrap.grantIfListed(userId);
        return users.findWithRolesById(userId.value()).orElseThrow().roles();
    }

    static DomainException accountConflict() {
        return new DomainException(IdentityErrorCode.IDENTITY_GOOGLE_ACCOUNT_CONFLICT);
    }
}
