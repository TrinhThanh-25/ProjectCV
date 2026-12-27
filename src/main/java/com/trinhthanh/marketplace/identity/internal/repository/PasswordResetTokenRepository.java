package com.trinhthanh.marketplace.identity.internal.repository;

import com.trinhthanh.marketplace.identity.internal.entity.PasswordResetToken;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** The Reset link each User was last sent. */
public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, UUID> {

    /**
     * Stores the User's token, replacing the last one. One statement, so two parallel requests cannot collide on the
     * one-row-per-User key (concurrency.md#conditional-updates).
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            insert into password_reset_tokens (id, user_id, token_hash, expires_at, created_at, updated_at)
            values (:id, :userId, :hash, :expiresAt, :now, :now)
            on conflict (user_id) do update
            set token_hash = excluded.token_hash, expires_at = excluded.expires_at, updated_at = excluded.updated_at
            """, nativeQuery = true)
    int upsert(
            @Param("id") UUID id,
            @Param("userId") UUID userId,
            @Param("hash") String hash,
            @Param("expiresAt") Instant expiresAt,
            @Param("now") Instant now);

    /**
     * Uses up the token: deletes it and returns its User, unless it is unknown or expired. Atomic, so two parallel
     * submits of one link cannot both succeed.
     */
    @Query(value = """
            delete from password_reset_tokens
            where token_hash = :hash and expires_at > :now
            returning user_id
            """, nativeQuery = true)
    Optional<UUID> consume(@Param("hash") String hash, @Param("now") Instant now);

    /**
     * Locks the User's Reset token row, if there is one, until the transaction ends. A write that will lock the User row
     * and may delete this row takes this lock first, because a Reset submit takes the two in that order.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t.id from PasswordResetToken t where t.userId = :userId")
    List<UUID> lockByUserId(@Param("userId") UUID userId);

    /** Drops the User's open Reset link: a credential change ends it. Call it with the User row locked. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from PasswordResetToken t where t.userId = :userId")
    int deleteByUserId(@Param("userId") UUID userId);

    /**
     * Deletes one batch of rows that expired before {@code cutoff}, skipping rows another instance holds
     * (concurrency.md#scheduled-jobs). Returns how many went.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            delete from password_reset_tokens
            where id in (
                select id from password_reset_tokens
                where expires_at < :cutoff
                order by id
                limit :batchSize
                for update skip locked)
            """, nativeQuery = true)
    int deleteExpiredBatch(@Param("cutoff") Instant cutoff, @Param("batchSize") int batchSize);
}
