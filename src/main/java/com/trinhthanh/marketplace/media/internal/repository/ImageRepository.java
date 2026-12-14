package com.trinhthanh.marketplace.media.internal.repository;

import com.trinhthanh.marketplace.media.internal.entity.Image;
import com.trinhthanh.marketplace.media.internal.entity.enums.ImageStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Images. */
public interface ImageRepository extends JpaRepository<Image, UUID> {

    /** How many Images of {@code ownerId} have this status: one indexed count over {@code (owner_id, status)}. */
    long countByOwnerIdAndStatus(UUID ownerId, ImageStatus status);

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
            set i.status = com.trinhthanh.marketplace.media.internal.entity.enums.ImageStatus.CONFIRMED,
                i.width = :width, i.height = :height, i.confirmedAt = :now, i.updatedAt = :now,
                i.updatedBy = :by, i.version = i.version + 1
            where i.id = :id and i.status = com.trinhthanh.marketplace.media.internal.entity.enums.ImageStatus.PENDING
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
            where i.id = :id and i.status = com.trinhthanh.marketplace.media.internal.entity.enums.ImageStatus.PENDING
            """)
    int deletePending(@Param("id") UUID id);

    /** How many of {@code ids} are CONFIRMED Images of {@code ownerId}: one query over {@code (owner_id, status)}. */
    @Query("""
            select count(i) from Image i
            where i.id in :ids and i.ownerId = :ownerId
              and i.status = com.trinhthanh.marketplace.media.internal.entity.enums.ImageStatus.CONFIRMED
            """)
    long countConfirmedOwnedBy(@Param("ids") Collection<UUID> ids, @Param("ownerId") UUID ownerId);

    /** What {@link #deleteStaleBatch} removed: enough to find the raw object. */
    interface DiscardedImage {
        UUID getId();

        UUID getOwnerId();
    }

    /**
     * Deletes one batch of PENDING Images created before {@code cutoff}, skipping rows another instance holds
     * (concurrency.md#scheduled-jobs). The status and the age are in the {@code WHERE} of the delete itself, so an Image
     * a Confirm has just flipped survives (ADR-0029). Returns the rows that went, to delete their raw objects. Run it
     * in a transaction ({@code StaleImageBatches}): the lock and the delete must share one.
     */
    @Query(value = """
            delete from images
            where id in (
                select id from images
                where status = 'PENDING' and created_at < :cutoff
                order by created_at
                limit :batchSize
                for update skip locked)
              and status = 'PENDING' and created_at < :cutoff
            returning id as id, owner_id as ownerId
            """, nativeQuery = true)
    List<DiscardedImage> deleteStaleBatch(@Param("cutoff") Instant cutoff, @Param("batchSize") int batchSize);
}
