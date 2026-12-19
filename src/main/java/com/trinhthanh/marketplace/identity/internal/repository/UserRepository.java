package com.trinhthanh.marketplace.identity.internal.repository;

import com.trinhthanh.marketplace.identity.internal.entity.User;
import com.trinhthanh.marketplace.identity.internal.entity.enums.AccountStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Users. The lockout counters and the password hash change by one UPDATE each, so a concurrent change cannot be
 * overwritten by a stale entity (concurrency.md). {@code versioned} keeps the row's version moving.
 */
public interface UserRepository extends JpaRepository<User, UUID>, AdminUserListRepository {

    boolean existsByEmail(String email);

    /** The roles are fetched with the user, because they go into the access token. */
    @EntityGraph(attributePaths = "roles")
    Optional<User> findByEmail(String email);

    @EntityGraph(attributePaths = "roles")
    Optional<User> findWithRolesById(UUID id);

    /**
     * Counts one more consecutive failure, unless the account is locked. Atomic, so concurrent failures all count. The
     * lock is checked here and not only before the attempt: a failure that passed that check just before a parallel one
     * set the lock must not count toward the next lock (concurrency.md#conditional-updates).
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update versioned User u
            set u.failedLoginCount = u.failedLoginCount + 1, u.updatedAt = :now
            where u.id = :id and (u.lockedUntil is null or u.lockedUntil <= :now)
            """)
    int incrementFailedLogins(@Param("id") UUID id, @Param("now") Instant now);

    /** Locks the account when the count has reached {@code max}, and starts the count again for after the lock. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update versioned User u
            set u.lockedUntil = :until, u.failedLoginCount = 0, u.updatedAt = :now
            where u.id = :id and u.failedLoginCount >= :max
            """)
    int lockIfFailuresReached(
            @Param("id") UUID id, @Param("max") int max, @Param("until") Instant until, @Param("now") Instant now);

    /** A successful sign-in clears the count and any lock that has run out. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update versioned User u
            set u.failedLoginCount = 0, u.lockedUntil = null, u.updatedAt = :now
            where u.id = :id and (u.failedLoginCount > 0 or u.lockedUntil is not null)
            """)
    int resetFailedLogins(@Param("id") UUID id, @Param("now") Instant now);

    /**
     * Sets the password of an ACTIVE User. Zero rows means the User is suspended (or unknown): a Suspension that
     * committed after the caller's check is seen here, and the row stays locked for the rest of the transaction, so
     * one committing later waits (concurrency.md#conditional-updates).
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update versioned User u
            set u.passwordHash = :hash, u.updatedAt = :now
            where u.id = :id and u.status = com.trinhthanh.marketplace.identity.internal.entity.enums.AccountStatus.ACTIVE
            """)
    int updatePasswordHashIfActive(@Param("id") UUID id, @Param("hash") String hash, @Param("now") Instant now);

    /** Removes the password, so only a Password reset or Google can sign the User in. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update versioned User u
            set u.passwordHash = null, u.updatedAt = :now
            where u.id = :id
            """)
    int clearPasswordHash(@Param("id") UUID id, @Param("now") Instant now);

    /**
     * Stores the display name when it differs from the stored one, so a repeated name writes nothing. The last write
     * wins: there is no version check. Zero rows means the User is unknown or already has this name.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update versioned User u
            set u.displayName = :displayName, u.updatedAt = :now
            where u.id = :id and u.displayName <> :displayName
            """)
    int updateDisplayName(@Param("id") UUID id, @Param("displayName") String displayName, @Param("now") Instant now);

    /** Stores the Avatar Image ID, or clears it on null. The last write wins. Zero rows means the User is unknown. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update versioned User u
            set u.avatarImageId = :imageId, u.updatedAt = :now
            where u.id = :id
            """)
    int updateAvatarImageId(@Param("id") UUID id, @Param("imageId") @Nullable UUID imageId, @Param("now") Instant now);

    /**
     * Switches the email to one the User has proven, which verifies it. Fails with a constraint violation when
     * another User holds the address: the unique key decides (persistence.md).
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update versioned User u
            set u.email = :email, u.emailVerifiedAt = :now, u.updatedAt = :now
            where u.id = :id
            """)
    int updateEmailVerified(@Param("id") UUID id, @Param("email") String email, @Param("now") Instant now);

    boolean existsByIdAndEmailVerifiedAtIsNotNull(UUID id);

    /** Marks the email as verified, once: a User who already is keeps the time they were first verified. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update versioned User u
            set u.emailVerifiedAt = :now, u.updatedAt = :now
            where u.id = :id and u.emailVerifiedAt is null
            """)
    int markEmailVerified(@Param("id") UUID id, @Param("now") Instant now);

    /**
     * Locks the User's row until the transaction ends, so writes that count or move a User's Addresses run one at a
     * time (concurrency.md#conditional-updates). Call inside a transaction.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u.id from User u where u.id = :id")
    Optional<UUID> lockById(@Param("id") UUID id);

    /**
     * Locks the User's row until the transaction ends, but only while its password hash is still {@code hash}. Empty
     * means the password was removed or replaced after the caller checked it, for example by the unverified takeover of
     * a Google sign-in. Postgres re-checks the condition after waiting for a concurrent writer, so the answer reflects
     * that writer's commit (concurrency.md#conditional-updates). Call inside a transaction.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u.id from User u where u.id = :id and u.passwordHash = :hash")
    Optional<UUID> lockIfPasswordHashIs(@Param("id") UUID id, @Param("hash") String hash);

    /**
     * Locks the User's row until the transaction ends, but only while the User is {@code ACTIVE}. Empty means the User
     * is suspended, or was suspended by a transaction that committed while this one waited: Postgres re-checks the
     * condition after the wait, so a Suspension is never missed (concurrency.md#conditional-updates). Call inside a
     * transaction, before the write that must not happen to a suspended User.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select u.id from User u
            where u.id = :id and u.status = com.trinhthanh.marketplace.identity.internal.entity.enums.AccountStatus.ACTIVE
            """)
    Optional<UUID> lockIfActive(@Param("id") UUID id);

    /** {@link #lockIfActive}, and only while the password hash is still {@code hash}. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select u.id from User u
            where u.id = :id and u.passwordHash = :hash
              and u.status = com.trinhthanh.marketplace.identity.internal.entity.enums.AccountStatus.ACTIVE
            """)
    Optional<UUID> lockIfActiveWithPasswordHash(@Param("id") UUID id, @Param("hash") String hash);

    /** What {@link #lockRow} returns: the User's row as it is after the lock was granted. */
    interface LockedRow {
        UUID getId();

        AccountStatus getStatus();

        String getEmail();

        @Nullable Instant getEmailVerifiedAt();

        @Nullable String getPasswordHash();
    }

    /**
     * Locks the User's row until the transaction ends and returns it as the last committed writer left it: Postgres
     * re-reads the row after waiting. This is the one lock of the locking rule in concurrency.md, taken before any
     * other row of that User. Call inside a transaction.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select u.id as id, u.status as status, u.email as email, u.emailVerifiedAt as emailVerifiedAt,
                   u.passwordHash as passwordHash
            from User u where u.id = :id
            """)
    Optional<LockedRow> lockRow(@Param("id") UUID id);

    boolean existsByIdAndStatus(UUID id, AccountStatus status);

    /**
     * Grants {@code ADMIN} to every ACTIVE User with a verified email in {@code emails}. A repeat, or a parallel run,
     * inserts nothing more. {@code emails} must not be empty and must be normalised. No suspended User is ever made an Admin
     * (error 0024).
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            insert into user_roles (user_id, role)
            select u.id, 'ADMIN' from users u
            where u.email in (:emails) and u.status = 'ACTIVE' and u.email_verified_at is not null
            for share of u
            on conflict do nothing
            """, nativeQuery = true)
    int grantAdminToVerified(@Param("emails") Collection<String> emails);

    /** Like {@link #grantAdminToVerified} for one User. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            insert into user_roles (user_id, role)
            select u.id, 'ADMIN' from users u
            where u.id = :id and u.email in (:emails) and u.status = 'ACTIVE' and u.email_verified_at is not null
            for share of u
            on conflict do nothing
            """, nativeQuery = true)
    int grantAdminToVerifiedUser(@Param("id") UUID id, @Param("emails") Collection<String> emails);

    /** Grants {@code SELLER} to a User with a verified email. A repeat, or a parallel call, inserts nothing more. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            insert into user_roles (user_id, role)
            select u.id, 'SELLER' from users u
            where u.id = :id and u.email_verified_at is not null
            for share of u
            on conflict do nothing
            """, nativeQuery = true)
    int grantSellerIfVerified(@Param("id") UUID id);
}
