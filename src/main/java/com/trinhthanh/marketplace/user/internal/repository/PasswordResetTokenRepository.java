package com.trinhthanh.marketplace.user.internal.repository;

import com.trinhthanh.marketplace.user.internal.entity.PasswordResetToken;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/** The Reset link each User was last sent. */
public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, UUID> {

    /**
     * Stores the User's token, replacing the last one. One statement, so two parallel requests cannot collide on the
     * one-row-per-User key (concurrency.md#conditional-updates).
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            insert into identity.password_reset_tokens (id, user_id, token_hash, expires_at, created_at, updated_at)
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
            delete from identity.password_reset_tokens
            where token_hash = :hash and expires_at > :now
            returning user_id
            """, nativeQuery = true)
    Optional<UUID> consume(@Param("hash") String hash, @Param("now") Instant now);

    /**
     * Deletes one batch of rows that expired before {@code cutoff}, skipping rows another instance holds
     * (concurrency.md#scheduled-jobs). Returns how many went.
     */
    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            delete from identity.password_reset_tokens
            where id in (
                select id from identity.password_reset_tokens
                where expires_at < :cutoff
                order by id
                limit :batchSize
                for update skip locked)
            """, nativeQuery = true)
    int deleteExpiredBatch(@Param("cutoff") Instant cutoff, @Param("batchSize") int batchSize);
}
