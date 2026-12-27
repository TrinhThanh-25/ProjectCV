package com.trinhthanh.marketplace.media.internal.service;

import com.trinhthanh.marketplace.media.exception.MediaErrorCode;
import com.trinhthanh.marketplace.media.internal.entity.Image;
import com.trinhthanh.marketplace.media.internal.entity.enums.ImageStatus;
import com.trinhthanh.marketplace.media.internal.repository.ImageRepository;
import com.trinhthanh.marketplace.media.internal.repository.ImageRepository.DiscardedImage;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The short database steps of an upload slot, a Confirm and the stale cleanup, each in its own transaction, so no S3 call ever runs inside one
 * (transactions.md#no-io-inside-a-transaction).
 */
@Service
class ImageRecords {

    /** What Confirm needs of an Image row. */
    record Snapshot(ImageStatus status, String contentType, int sizeBytes) {}

    private final ImageRepository images;
    private final Clock clock;
    private final int maxPending;

    ImageRecords(ImageRepository images, Clock clock, UploadSlotSettings settings) {
        this.images = images;
        this.clock = clock;
        this.maxPending = settings.maxPending();
    }

    /**
     * Records a PENDING Image, refusing the slot when the owner already holds {@code maxPending} of them. A soft cap by
     * decision: the count takes no lock, so parallel requests may overshoot it slightly, and the rate limit bounds how
     * far.
     */
    @Transactional
    UUID register(UUID ownerId, String contentType, int sizeBytes) {
        if (images.countByOwnerIdAndStatus(ownerId, ImageStatus.PENDING) >= maxPending) {
            throw new DomainException(MediaErrorCode.MEDIA_TOO_MANY_PENDING);
        }
        return images.save(Image.pending(ownerId, contentType, sizeBytes)).getId();
    }

    /** Deletes up to {@code batchSize} PENDING Images created before {@code cutoff} and returns them. */
    @Transactional
    List<DiscardedImage> deleteBatch(Instant cutoff, int batchSize) {
        return images.deleteStaleBatch(cutoff, batchSize);
    }

    @Transactional(readOnly = true)
    Optional<Snapshot> findOwned(UUID imageId, UUID ownerId) {
        return images.findByIdAndOwnerId(imageId, ownerId).map(ImageRecords::snapshot);
    }

    /** Whether the Image exists and is CONFIRMED. A deleted Image is not. */
    @Transactional(readOnly = true)
    boolean isConfirmed(UUID imageId) {
        return images.findById(imageId)
                .map(i -> i.getStatus() == ImageStatus.CONFIRMED)
                .orElse(false);
    }

    /**
     * Flips PENDING to CONFIRMED, recording {@code confirmedBy} as {@code updated_by} like the auditing of an entity
     * save would (persistence.md#tables-and-columns). False if the Image was not PENDING any more.
     */
    @Transactional
    boolean markConfirmed(UUID imageId, int width, int height, UUID confirmedBy) {
        return images.confirm(imageId, width, height, clock.instant(), confirmedBy) == 1;
    }

    /** Deletes the row of a PENDING Image. */
    @Transactional
    void discardPending(UUID imageId) {
        images.deletePending(imageId);
    }

    private static Snapshot snapshot(Image image) {
        return new Snapshot(image.getStatus(), image.getContentType(), image.getSizeBytes());
    }
}
