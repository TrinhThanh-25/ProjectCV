package com.trinhthanh.marketplace.identity.internal.repository;

import com.trinhthanh.marketplace.identity.internal.entity.RefreshToken;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Refresh tokens, found by the hash of the token a client presents. */
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /**
     * Marks a token used, once. The condition makes this the arbiter of a race: of two requests with the same token,
     * one changes a row and the other changes none, and that one is reuse (security.md#refresh-token).
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update RefreshToken t
            set t.usedAt = :now, t.updatedAt = :now
            where t.id = :id and t.usedAt is null
            """)
    int markUsed(@Param("id") UUID id, @Param("now") Instant now);

    /** Deletes the Session's tokens that were never used. A used one stays, because reuse detection still needs it. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from RefreshToken t where t.sessionId = :sessionId and t.usedAt is null")
    int deleteUnusedBySession(@Param("sessionId") UUID sessionId);
}
