package com.trinhthanh.marketplace.user.internal.repository;

import com.trinhthanh.marketplace.user.internal.entity.Session;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Sessions. A revoked Session keeps its row until the cleanup job, because reuse detection still needs its tokens. */
public interface SessionRepository extends JpaRepository<Session, UUID> {

    /** Revokes one Session, once: a later call finds nothing to change. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update versioned Session s
            set s.revokedAt = :now, s.updatedAt = :now
            where s.id = :id and s.revokedAt is null
            """)
    int revoke(@Param("id") UUID id, @Param("now") Instant now);

    /**
     * A refresh keeps the Session alive for another stretch, unless it was revoked meanwhile. The guard makes a
     * Suspension and a refresh of one Session resolve in the row lock: whichever goes second sees the other's result.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update versioned Session s
            set s.lastUsedAt = :now, s.expiresAt = :expiresAt, s.updatedAt = :now
            where s.id = :id and s.revokedAt is null
            """)
    int slide(@Param("id") UUID id, @Param("now") Instant now, @Param("expiresAt") Instant expiresAt);
}
