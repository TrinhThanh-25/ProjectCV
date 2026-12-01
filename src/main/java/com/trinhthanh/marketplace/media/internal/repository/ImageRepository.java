package com.trinhthanh.marketplace.media.internal.repository;

import com.trinhthanh.marketplace.media.internal.entity.Image;
import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Images. */
public interface ImageRepository extends JpaRepository<Image, UUID> {

    /** The Image, only if {@code ownerId} owns it: another User's Image is as good as missing. */
    Optional<Image> findByIdAndOwnerId(UUID id, UUID ownerId);

    /**
     * Flips a PENDING Image to CONFIRMED. The status is in the {@code WHERE}, so of two concurrent Confirms one gets
     * a row and the other none (concurrency.md#conditional-updates, ADR-0029). Zero rows means the Image is already
     * CONFIRMED or gone.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Image i
            set i.status = com.trinhthanh.marketplace.media.internal.entity.ImageStatus.CONFIRMED,
                i.width = :width, i.height = :height, i.confirmedAt = :now, i.updatedAt = :now,
                i.updatedBy = :by, i.version = i.version + 1
            where i.id = :id and i.status = com.trinhthanh.marketplace.media.internal.entity.ImageStatus.PENDING
            """)
    int confirm(
            @Param("id") UUID id,
            @Param("width") int width,
            @Param("height") int height,
            @Param("now") Instant now,
            @Param("by") UUID by);

    /** Deletes a PENDING Image. A CONFIRMED one is never deleted. Returns how many rows went. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            delete from Image i
            where i.id = :id and i.status = com.trinhthanh.marketplace.media.internal.entity.ImageStatus.PENDING
            """)
    int deletePending(@Param("id") UUID id);

    /** How many of {@code ids} are CONFIRMED Images of {@code ownerId}: one query over {@code (owner_id, status)}. */
    @Query("""
            select count(i) from Image i
            where i.id in :ids and i.ownerId = :ownerId
              and i.status = com.trinhthanh.marketplace.media.internal.entity.ImageStatus.CONFIRMED
            """)
    long countConfirmedOwnedBy(@Param("ids") Collection<UUID> ids, @Param("ownerId") UUID ownerId);
}
