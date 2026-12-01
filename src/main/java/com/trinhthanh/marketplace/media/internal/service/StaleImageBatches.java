package com.trinhthanh.marketplace.media.internal.service;

import com.trinhthanh.marketplace.media.internal.repository.ImageRepository;
import com.trinhthanh.marketplace.media.internal.repository.ImageRepository.DiscardedImage;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * One batch of the cleanup job in its own short transaction, so the job itself stays outside any transaction and no S3
 * call ever runs inside one (transactions.md). It is a separate bean because a call from the job's own class would skip
 * the transaction proxy.
 */
@Service
class StaleImageBatches {

    private final ImageRepository images;

    StaleImageBatches(ImageRepository images) {
        this.images = images;
    }

    /** Deletes up to {@code batchSize} PENDING Images created before {@code cutoff} and returns them. */
    @Transactional
    List<DiscardedImage> deleteBatch(Instant cutoff, int batchSize) {
        return images.deleteStaleBatch(cutoff, batchSize);
    }
}
