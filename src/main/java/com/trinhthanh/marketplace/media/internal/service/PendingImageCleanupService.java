package com.trinhthanh.marketplace.media.internal.service;

import com.trinhthanh.marketplace.media.internal.integration.ImageStorage;
import com.trinhthanh.marketplace.media.internal.repository.ImageRepository.DiscardedImage;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * The hourly job that discards PENDING Images nobody Confirmed within the configured time (24 hours): the row first,
 * by a delete that carries the status and the age, then the raw object. A CONFIRMED Image is never touched. It runs
 * under a ShedLock lock and deletes in batches that skip rows another instance holds (concurrency.md#scheduled-jobs).
 * No S3 call runs inside a database transaction: each batch delete commits before its objects are deleted
 * (transactions.md).
 */
@Slf4j
@Service
public class PendingImageCleanupService {

    static final int BATCH_SIZE = 500;

    private final StaleImageBatches batches;
    private final ImageStorage storage;
    private final Clock clock;
    private final Duration pendingTtl;

    public PendingImageCleanupService(
            StaleImageBatches batches, ImageStorage storage, Clock clock, PendingImageSettings settings) {
        this.batches = batches;
        this.storage = storage;
        this.clock = clock;
        this.pendingTtl = settings.pendingTtl();
    }

    @Scheduled(cron = "0 15 * * * *", zone = "UTC")
    @SchedulerLock(name = "media-pending-image-cleanup", lockAtMostFor = "PT30M", lockAtLeastFor = "PT1M")
    public void scheduledRun() {
        log.info("Media cleanup discarded {} unconfirmed images", discardStale());
    }

    /** Discards every PENDING Image older than the configured time, a batch at a time. Returns how many went. */
    public int discardStale() {
        var cutoff = clock.instant().minus(pendingTtl);
        int total = 0;
        List<DiscardedImage> batch;
        do {
            batch = batches.deleteBatch(cutoff, BATCH_SIZE);
            total += batch.size();
            batch.forEach(this::deleteRawObject);
        } while (batch.size() == BATCH_SIZE);
        return total;
    }

    /** Best effort: the S3 lifecycle rule on {@code pending/} catches what a failure leaves behind. */
    private void deleteRawObject(DiscardedImage image) {
        try {
            storage.delete(ImageKeys.pending(image.getOwnerId(), image.getId()));
        } catch (RuntimeException e) {
            log.warn("Media cleanup could not delete the raw upload of image {}", image.getId(), e);
        }
    }
}
