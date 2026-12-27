package com.trinhthanh.marketplace.identity.internal.service;

import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * The one lock on a User's account (concurrency.md#locking-rule). A write that depends on the User's state, or on one
 * of their credential rows, calls {@link #lock} first, before it touches any other row of that User, and decides on
 * the returned row. It joins the caller's transaction and fails without one: a lock outside it would be released at
 * once.
 */
@Service
public class UserLocks {

    private final UserRepository users;

    UserLocks(UserRepository users) {
        this.users = users;
    }

    /**
     * Locks the User row and returns it as the last committed writer left it.
     *
     * @throws DomainException {@code IDENTITY_USER_NOT_FOUND} when there is no such User
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public LockedUser lock(UUID userId) {
        return tryLock(userId).orElseThrow(() -> new DomainException(IdentityErrorCode.IDENTITY_USER_NOT_FOUND));
    }

    /** {@link #lock}, for a caller that answers a missing User in its own way. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<LockedUser> tryLock(UUID userId) {
        return users.lockRow(userId).map(LockedUser::of);
    }
}
