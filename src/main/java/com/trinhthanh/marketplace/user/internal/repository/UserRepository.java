package com.trinhthanh.marketplace.user.internal.repository;

import com.trinhthanh.marketplace.user.internal.entity.User;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Users. The lockout counters and the password hash change by one UPDATE each, so a concurrent change cannot be
 * overwritten by a stale entity (concurrency.md). {@code versioned} keeps the row's version moving.
 */
public interface UserRepository extends JpaRepository<User, UUID> {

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
            where u.id = :id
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

    boolean existsByIdAndEmailVerifiedAtIsNotNull(UUID id);

    /** Marks the email as verified, once: a User who already is keeps the time they were first verified. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update versioned User u
            set u.emailVerifiedAt = :now, u.updatedAt = :now
            where u.id = :id and u.emailVerifiedAt is null
            """)
    int markEmailVerified(@Param("id") UUID id, @Param("now") Instant now);
}
