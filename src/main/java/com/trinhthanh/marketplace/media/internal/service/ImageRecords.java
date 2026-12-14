package com.trinhthanh.marketplace.media.internal.service;

import com.trinhthanh.marketplace.media.internal.entity.Image;
import com.trinhthanh.marketplace.media.internal.entity.enums.ImageStatus;
import com.trinhthanh.marketplace.media.internal.repository.ImageRepository;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The short database steps of a Confirm, each in its own transaction, so no S3 call ever runs inside one
 * (transactions.md#no-io-inside-a-transaction).
 */
@Service
class ImageRecords {

    /** What Confirm needs of an Image row. */
    record Snapshot(ImageStatus status, String contentType, int sizeBytes) {}

    private final ImageRepository images;
    private final Clock clock;

    ImageRecords(ImageRepository images, Clock clock) {
        this.images = images;
        this.clock = clock;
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
