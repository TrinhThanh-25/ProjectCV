package com.trinhthanh.marketplace.media.internal.service;

import com.trinhthanh.marketplace.media.exception.MediaErrorCode;
import com.trinhthanh.marketplace.media.internal.entity.Image;
import com.trinhthanh.marketplace.media.internal.entity.enums.ImageStatus;
import com.trinhthanh.marketplace.media.internal.repository.ImageRepository;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Records a PENDING Image. Its own short transaction, so no S3 call ever runs inside one (transactions.md). */
@Service
class PendingImageService {

    private final ImageRepository images;
    private final int maxPending;

    PendingImageService(ImageRepository images, UploadSlotSettings settings) {
        this.images = images;
        this.maxPending = settings.maxPending();
    }

    /**
     * Refuses the slot when the owner already holds {@code maxPending} PENDING Images. A soft cap by decision: the count
     * takes no lock, so parallel requests may overshoot it slightly, and the rate limit bounds how far.
     */
    @Transactional
    UUID register(UUID ownerId, String contentType, int sizeBytes) {
        if (images.countByOwnerIdAndStatus(ownerId, ImageStatus.PENDING) >= maxPending) {
            throw new DomainException(MediaErrorCode.MEDIA_TOO_MANY_PENDING);
        }
        return images.save(Image.pending(ownerId, contentType, sizeBytes)).getId();
    }
}
