package com.trinhthanh.marketplace.user.internal.repository;

import com.trinhthanh.marketplace.user.internal.entity.EmailVerificationCode;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/** The Verification code each User was last sent. */
public interface EmailVerificationCodeRepository extends JpaRepository<EmailVerificationCode, UUID> {

    Optional<EmailVerificationCode> findByUserId(UUID userId);

    /**
     * Takes one guess against the User's code: counts it, unless the code is expired or already had {@code max}
     * guesses. Atomic, so parallel requests cannot make more than {@code max} guesses between them
     * (concurrency.md#conditional-updates). Zero rows means the code is expired, burned, or was never sent.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update EmailVerificationCode c
            set c.attempts = c.attempts + 1, c.updatedAt = :now
            where c.userId = :userId and c.expiresAt > :now and c.attempts < :max
            """)
    int claimAttempt(@Param("userId") UUID userId, @Param("max") int max, @Param("now") Instant now);

    /**
     * Replaces the User's code in place, with no guesses against it. One UPDATE, so two parallel requests cannot collide
     * on the one-row-per-User key. Zero rows means the User has no code yet.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update EmailVerificationCode c
            set c.codeHash = :hash, c.expiresAt = :expiresAt, c.attempts = 0, c.updatedAt = :now
            where c.userId = :userId
            """)
    int replaceCode(
            @Param("userId") UUID userId,
            @Param("hash") String hash,
            @Param("expiresAt") Instant expiresAt,
            @Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from EmailVerificationCode c where c.userId = :userId")
    int deleteByUserId(@Param("userId") UUID userId);

    /**
     * Deletes one batch of rows that expired before {@code cutoff}, skipping rows another instance holds
     * (concurrency.md#scheduled-jobs). Returns how many went.
     */
    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            delete from identity.email_verification_codes
            where id in (
                select id from identity.email_verification_codes
                where expires_at < :cutoff
                order by id
                limit :batchSize
                for update skip locked)
            """, nativeQuery = true)
    int deleteExpiredBatch(@Param("cutoff") Instant cutoff, @Param("batchSize") int batchSize);
}
