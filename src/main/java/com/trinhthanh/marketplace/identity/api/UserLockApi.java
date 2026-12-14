package com.trinhthanh.marketplace.identity.api;

import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.id.UserId;

/**
 * Lets another module serialise its writes on one User (concurrency.md#conditional-updates). The {@code user} module
 * locks the owning User's row before it counts or moves that User's Addresses.
 */
public interface UserLockApi {

    /**
     * Locks the User's row ({@code SELECT … FOR UPDATE}) until the caller's transaction ends. The lock is useful only
     * inside that transaction, so a call without one is a bug and fails.
     *
     * @throws com.trinhthanh.marketplace.shared.error.DomainException with
     *     {@link IdentityErrorCode#IDENTITY_USER_NOT_FOUND} when no such User exists
     * @throws org.springframework.transaction.IllegalTransactionStateException when no transaction is active
     */
    void lockUser(UserId userId);
}
