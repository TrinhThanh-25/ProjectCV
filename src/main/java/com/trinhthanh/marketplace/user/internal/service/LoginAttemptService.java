package com.trinhthanh.marketplace.user.internal.service;

import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.user.UserErrorCode;
import com.trinhthanh.marketplace.user.internal.entity.User;
import com.trinhthanh.marketplace.user.internal.repository.UserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Login lockout (security.md#abuse-protection): the fifth consecutive failure locks the account for a fixed 15
 * minutes. Login and change password both use it, so a wrong current password counts too.
 */
@Service
public class LoginAttemptService {

    static final int MAX_FAILURES = 5;
    static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private final UserRepository users;
    private final Clock clock;

    public LoginAttemptService(UserRepository users, Clock clock) {
        this.users = users;
        this.clock = clock;
    }

    /** Throws 423 {@code USER_LOGIN_LOCKED} with {@code Retry-After} while the account is locked. */
    public void ensureNotLocked(User user) {
        Instant now = clock.instant();
        Instant until = user.getLockedUntil();
        if (until != null && until.isAfter(now)) {
            long seconds = Math.max(1, Math.ceilDiv(Duration.between(now, until).toMillis(), 1000L));
            throw new DomainException(
                    UserErrorCode.USER_LOGIN_LOCKED,
                    UserErrorCode.USER_LOGIN_LOCKED.description(),
                    Map.of("Retry-After", Long.toString(seconds)));
        }
    }

    /**
     * Counts one failed attempt, and locks the account when the count reaches the limit. Both statements are single
     * UPDATEs, so concurrent failures cannot undercount (concurrency.md).
     */
    // REQUIRES_NEW: the caller throws right after, which rolls its own transaction back. The failure must survive that.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(UUID userId) {
        Instant now = clock.instant();
        users.incrementFailedLogins(userId, now);
        users.lockIfFailuresReached(userId, MAX_FAILURES, now.plus(LOCK_DURATION), now);
    }
}
