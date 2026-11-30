package com.trinhthanh.marketplace.user.internal.service.google;

import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.user.UserErrorCode;
import com.trinhthanh.marketplace.user.UserRegisteredEvent;
import com.trinhthanh.marketplace.user.internal.entity.GoogleAccount;
import com.trinhthanh.marketplace.user.internal.entity.User;
import com.trinhthanh.marketplace.user.internal.repository.GoogleAccountRepository;
import com.trinhthanh.marketplace.user.internal.repository.UserRepository;
import com.trinhthanh.marketplace.user.internal.service.auth.AuthService;
import com.trinhthanh.marketplace.user.internal.service.session.IssuedTokens;
import com.trinhthanh.marketplace.user.internal.service.session.SessionService;
import java.time.Clock;
import java.util.Optional;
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
        User user = users.saveAndFlush(User.registerWithGoogle(email, displayName, clock.instant()));
        googleAccounts.saveAndFlush(GoogleAccount.link(user.getId(), googleSub));
        UserId userId = new UserId(user.getId());
        IssuedTokens tokens = sessions.open(userId, user.roles(), userAgent);
        events.publishEvent(new UserRegisteredEvent(userId, email, displayName, user.getCreatedAt()));
        return tokens;
    }

    static DomainException accountConflict() {
        return new DomainException(UserErrorCode.USER_GOOGLE_ACCOUNT_CONFLICT);
    }
}
