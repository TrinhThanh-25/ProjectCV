package com.trinhthanh.marketplace.user.internal.repository;

import com.trinhthanh.marketplace.user.internal.entity.EmailVerificationCode;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from EmailVerificationCode c where c.userId = :userId")
    int deleteByUserId(@Param("userId") UUID userId);
}
