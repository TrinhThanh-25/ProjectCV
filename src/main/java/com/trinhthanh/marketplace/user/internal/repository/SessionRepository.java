package com.trinhthanh.marketplace.user.internal.repository;

import com.trinhthanh.marketplace.user.internal.entity.Session;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Sessions. A revoked Session keeps its row until the cleanup job, because reuse detection still needs its tokens. */
public interface SessionRepository extends JpaRepository<Session, UUID> {

    /** The Sessions that can still be refreshed, the most recently used first. */
    @Query("""
            select s from Session s
            where s.userId = :userId and s.revokedAt is null and s.expiresAt > :now
            order by s.lastUsedAt desc, s.id
            """)
    List<Session> findActive(@Param("userId") UUID userId, @Param("now") Instant now);

    /** Revokes one Session, once: a later call finds nothing to change. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update versioned Session s
            set s.revokedAt = :now, s.updatedAt = :now
            where s.id = :id and s.revokedAt is null
            """)
    int revoke(@Param("id") UUID id, @Param("now") Instant now);

    /** Revokes an active Session of this user. Zero rows means it is unknown, someone else's, or already over. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update versioned Session s
            set s.revokedAt = :now, s.updatedAt = :now
            where s.id = :id and s.userId = :userId and s.revokedAt is null and s.expiresAt > :now
            """)
    int revokeOwned(@Param("id") UUID id, @Param("userId") UUID userId, @Param("now") Instant now);

    /** Revokes every Session of the user that is not revoked yet. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update versioned Session s
            set s.revokedAt = :now, s.updatedAt = :now
            where s.userId = :userId and s.revokedAt is null
            """)
    int revokeAll(@Param("userId") UUID userId, @Param("now") Instant now);

    /** Revokes every active Session of the user except {@code keep}. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update versioned Session s
            set s.revokedAt = :now, s.updatedAt = :now
            where s.userId = :userId and s.id <> :keep and s.revokedAt is null
            """)
    int revokeAllExcept(@Param("userId") UUID userId, @Param("keep") UUID keep, @Param("now") Instant now);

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

    /**
     * Claims a batch of Sessions that can no longer be used: expired and never revoked, or revoked before
     * {@code revokedBefore}. A Session revoked more recently is kept even past its expiry, because reuse detection
     * still needs its tokens. Rows another instance has already claimed are skipped (concurrency.md#scheduled-jobs).
     * Call inside a transaction.
     */
    @Query(value = """
            select id from identity.sessions
            where (revoked_at is null and expires_at < :now) or revoked_at < :revokedBefore
            order by id
            limit :batch
            for update skip locked
            """, nativeQuery = true)
    List<UUID> claimDeletable(
            @Param("now") Instant now, @Param("revokedBefore") Instant revokedBefore, @Param("batch") int batch);

    /** Deletes Sessions. Their refresh tokens go with them (ON DELETE CASCADE). */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from Session s where s.id in :ids")
    int deleteByIds(@Param("ids") List<UUID> ids);
}
