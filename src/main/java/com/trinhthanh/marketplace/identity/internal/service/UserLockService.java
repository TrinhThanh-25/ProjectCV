package com.trinhthanh.marketplace.identity.internal.service;

import com.trinhthanh.marketplace.identity.api.UserLockApi;
import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository;
import com.trinhthanh.marketplace.shared.error.DomainException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * The {@link UserLockApi}. {@code MANDATORY} deviates from the {@code REQUIRED} default of transactions.md on purpose:
 * a row lock is useful only inside the caller's transaction, so a call without one must fail rather than open a
 * transaction of its own, take the lock and release it on return.
 */
@Service
public class UserLockService implements UserLockApi {

    private final UserRepository users;

    public UserLockService(UserRepository users) {
        this.users = users;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockUser(UserId userId) {
        if (users.lockById(userId.value()).isEmpty()) {
            throw new DomainException(IdentityErrorCode.IDENTITY_USER_NOT_FOUND);
        }
    }
}
