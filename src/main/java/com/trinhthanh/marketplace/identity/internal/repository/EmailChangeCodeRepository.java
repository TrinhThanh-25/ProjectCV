package com.trinhthanh.marketplace.identity.internal.repository;

import com.trinhthanh.marketplace.identity.internal.entity.EmailChangeCode;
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

/** The Pending email each User last asked for, with its code. */
public interface EmailChangeCodeRepository extends JpaRepository<EmailChangeCode, UUID> {

    Optional<EmailChangeCode> findByUserId(UUID userId);

    /**
     * Takes one guess against the User's code: counts it, unless the code is expired or already had {@code max}
     * guesses. Atomic, so parallel requests cannot make more than {@code max} guesses between them (ADR-0029). Zero
     * rows means the code is expired, burned, or was never sent.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update EmailChangeCode c
            set c.attempts = c.attempts + 1, c.updatedAt = :now
            where c.userId = :userId and c.expiresAt > :now and c.attempts < :max
            """)
    int claimAttempt(@Param("userId") UUID userId, @Param("max") int max, @Param("now") Instant now);

    /**
     * Stores the User's one Pending email row: inserts it, or replaces the address and code in place with no guesses
     * against them. One statement, so two parallel requests cannot collide on the one-row-per-User key and the row
     * never mixes the address of one with the code of the other.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            insert into email_change_codes
                (id, user_id, pending_email, code_hash, expires_at, attempts, created_at, updated_at)
            values (:id, :userId, :pendingEmail, :hash, :expiresAt, 0, :now, :now)
            on conflict (user_id) do update
            set pending_email = excluded.pending_email, code_hash = excluded.code_hash,
                expires_at = excluded.expires_at, attempts = 0, updated_at = excluded.updated_at
            """, nativeQuery = true)
    int upsert(
            @Param("id") UUID id,
            @Param("userId") UUID userId,
            @Param("pendingEmail") String pendingEmail,
            @Param("hash") String hash,
            @Param("expiresAt") Instant expiresAt,
            @Param("now") Instant now);

    /** Deletes the row if it is still this one and unexpired (ADR-0029). Zero rows means another request got there. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from EmailChangeCode c where c.id = :id and c.expiresAt > :now")
    int deleteIfUnexpired(@Param("id") UUID id, @Param("now") Instant now);

    /**
     * Locks the User's Pending email row, if there is one, until the transaction ends. A write that will lock the User
     * row and may then delete this row takes this lock first, because a proof takes the two in that order. Call inside a
     * transaction.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c.id from EmailChangeCode c where c.userId = :userId")
    List<UUID> lockByUserId(@Param("userId") UUID userId);

    /**
     * Deletes the row only while it still holds this code. A newer start replaces the code in place and keeps the row
     * id, so the id alone would delete the newer issuance too.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from EmailChangeCode c where c.id = :id and c.codeHash = :codeHash")
    int deleteIssued(@Param("id") UUID id, @Param("codeHash") String codeHash);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from EmailChangeCode c where c.userId = :userId")
    int deleteByUserId(@Param("userId") UUID userId);

    /** Deletes one batch of Pending email rows that expired before {@code cutoff}. Returns how many went. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            delete from email_change_codes
            where id in (
                select id from email_change_codes
                where expires_at < :cutoff
                order by id
                limit :batchSize
                for update skip locked)
            """, nativeQuery = true)
    int deleteExpiredBatch(@Param("cutoff") Instant cutoff, @Param("batchSize") int batchSize);

    /** The User's Pending email, while its code has not expired. */
    @Query("select c.pendingEmail from EmailChangeCode c where c.userId = :userId and c.expiresAt > :now")
    Optional<String> findLivePendingEmail(@Param("userId") UUID userId, @Param("now") Instant now);
}
