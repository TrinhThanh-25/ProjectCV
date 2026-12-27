package com.trinhthanh.marketplace.identity.internal.service;

import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.internal.entity.enums.AccountStatus;
import com.trinhthanh.marketplace.identity.internal.repository.UserRepository.LockedRow;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A User's row, read under its lock. The caller decides on these values and on no value read before the lock
 * (concurrency.md#locking-rule).
 */
public record LockedUser(
        UUID id,
        AccountStatus status,
        String email,
        @Nullable Instant emailVerifiedAt,
        @Nullable String passwordHash) {

    static LockedUser of(LockedRow row) {
        return new LockedUser(
                row.getId(), row.getStatus(), row.getEmail(), row.getEmailVerifiedAt(), row.getPasswordHash());
    }

    public boolean verified() {
        return emailVerifiedAt != null;
    }

    /**
     * Refuses a suspended User.
     *
     * @throws DomainException {@code IDENTITY_ACCOUNT_SUSPENDED} (403)
     */
    public LockedUser requireActive() {
        if (status != AccountStatus.ACTIVE) {
            throw new DomainException(IdentityErrorCode.IDENTITY_ACCOUNT_SUSPENDED);
        }
        return this;
    }

    public boolean passwordHashIs(String hash) {
        // Constant time: the stored hash is compared with the one the caller checked.
        return passwordHash != null
                && java.security.MessageDigest.isEqual(
                        hash.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                        passwordHash.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
