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

    /** Sets only the display name. Zero rows means the User has no entry. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Recipient r set r.displayName = :displayName, r.updatedAt = :now where r.userId = :userId")
    int updateDisplayName(
            @Param("userId") UUID userId, @Param("displayName") String displayName, @Param("now") Instant now);

    /** Sets only the email. Zero rows means the User has no entry. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Recipient r set r.email = :email, r.updatedAt = :now where r.userId = :userId")
    int updateEmail(@Param("userId") UUID userId, @Param("email") String email, @Param("now") Instant now);
}
