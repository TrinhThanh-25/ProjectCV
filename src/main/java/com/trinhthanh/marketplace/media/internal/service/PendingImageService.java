package com.trinhthanh.marketplace.media.internal.service;

import com.trinhthanh.marketplace.media.internal.entity.Image;
import com.trinhthanh.marketplace.media.internal.repository.ImageRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Records a PENDING Image. Its own short transaction, so no S3 call ever runs inside one (transactions.md). */
@Service
class PendingImageService {

    private final ImageRepository images;

    PendingImageService(ImageRepository images, UploadSlotSettings settings) {
        this.images = images;
    }

    /** Records a PENDING Image for the owner. */
    @Transactional
    UUID register(UUID ownerId, String contentType, int sizeBytes) {
        return images.save(Image.pending(ownerId, contentType, sizeBytes)).getId();
    }
}
