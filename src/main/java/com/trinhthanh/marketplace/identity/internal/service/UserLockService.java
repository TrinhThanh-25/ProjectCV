package com.trinhthanh.marketplace.identity.internal.service;

import com.trinhthanh.marketplace.identity.api.UserLockApi;
import com.trinhthanh.marketplace.identity.id.UserId;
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

    private final UserLocks locks;

    public UserLockService(UserLocks locks) {
        this.locks = locks;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockUser(UserId userId) {
        locks.lock(userId.value());
    }
}
