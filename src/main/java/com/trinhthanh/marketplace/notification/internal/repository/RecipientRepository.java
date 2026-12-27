package com.trinhthanh.marketplace.notification.internal.repository;

import com.trinhthanh.marketplace.notification.internal.entity.Recipient;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** The Recipient directory. */
public interface RecipientRepository extends JpaRepository<Recipient, UUID> {

    /**
     * Creates the User's entry, or does nothing when it exists. The change events own the later values, so a late or
     * repeated registration never overwrites them. One statement keyed on the User, so a parallel delivery leaves one
     * row.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            insert into recipients (user_id, email, display_name, created_at, updated_at)
            values (:userId, :email, :displayName, :now, :now)
            on conflict (user_id) do nothing
            """, nativeQuery = true)
    int insertIfAbsent(
            @Param("userId") UUID userId,
            @Param("email") String email,
            @Param("displayName") String displayName,
            @Param("now") Instant now);

    /**
     * Sets only the display name, and only if {@code changedAt} is newer than the change already applied. Zero rows
     * means the User has no entry, or an older event arrived late.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Recipient r set r.displayName = :displayName, r.displayNameChangedAt = :changedAt, r.updatedAt = :now
            where r.userId = :userId and (r.displayNameChangedAt is null or r.displayNameChangedAt < :changedAt)
            """)
    int updateDisplayName(
            @Param("userId") UUID userId,
            @Param("displayName") String displayName,
            @Param("changedAt") Instant changedAt,
            @Param("now") Instant now);

    /** Sets only the email, under the same newer-only rule as {@link #updateDisplayName}. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Recipient r set r.email = :email, r.emailChangedAt = :changedAt, r.updatedAt = :now
            where r.userId = :userId and (r.emailChangedAt is null or r.emailChangedAt < :changedAt)
            """)
    int updateEmail(
            @Param("userId") UUID userId,
            @Param("email") String email,
            @Param("changedAt") Instant changedAt,
            @Param("now") Instant now);
}
