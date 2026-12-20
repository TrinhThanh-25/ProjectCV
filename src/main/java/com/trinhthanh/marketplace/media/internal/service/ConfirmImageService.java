package com.trinhthanh.marketplace.media.internal.service;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.media.exception.MediaErrorCode;
import com.trinhthanh.marketplace.media.internal.entity.enums.ImageStatus;
import com.trinhthanh.marketplace.media.internal.integration.ImageDimensions;
import com.trinhthanh.marketplace.media.internal.integration.ImageSize;
import com.trinhthanh.marketplace.media.internal.integration.ImageStorage;
import com.trinhthanh.marketplace.media.internal.integration.ProcessedImage;
import com.trinhthanh.marketplace.media.internal.integration.VipsImageProcessor;
import com.trinhthanh.marketplace.media.internal.integration.exception.ImageRejectedException;
import com.trinhthanh.marketplace.media.internal.service.ImageRecords.Snapshot;
import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shared.error.ResourceNotFoundException;
import com.trinhthanh.marketplace.shared.image.ImageResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Confirms an uploaded Image (media-upload spec, Confirm rules): checks the object, writes the three WebP sizes, flips
 * the row and deletes the raw upload. Not transactional: every S3 call and the processing run outside any transaction,
 * and the database steps are short transactions of their own ({@link ImageRecords}). It logs the Image ID, the
 * outcome and the processing time, and never a presigned URL.
 */
@Slf4j
@Service
public class ConfirmImageService {

    private static final int MIN_EDGE = 100;
    private static final int MAX_EDGE = 10_000;
    private static final long MAX_PIXELS = 50_000_000L;
    private static final String WEBP = "image/webp";

    private final ImageRecords records;
    private final ImageStorage storage;
    private final VipsImageProcessor processor;
    private final ImageUrls imageUrls;
    private final ProcessingPermits permits;

    public ConfirmImageService(
            ImageRecords records,
            ImageStorage storage,
            VipsImageProcessor processor,
            ImageUrls imageUrls,
            ProcessingPermits permits) {
        this.permits = permits;
        this.records = records;
        this.storage = storage;
        this.processor = processor;
        this.imageUrls = imageUrls;
    }

    /** Confirms the caller's own Image. Another User's Image is a 404, the same as a missing one. */
    public ImageResponse confirm(UserId owner, UUID imageId) {
        long started = System.nanoTime();
        Snapshot image = records.findOwned(imageId, owner.value())
                .orElseThrow(() -> new ResourceNotFoundException(
                        MediaErrorCode.MEDIA_IMAGE_NOT_FOUND, MediaErrorCode.MEDIA_IMAGE_NOT_FOUND.description()));
        if (image.status() == ImageStatus.CONFIRMED) {
            log.info("Confirm image={} outcome=already-confirmed processingMs={}", imageId, elapsedMs(started));
            return imageUrls.of(imageId);
        }

        String rawKey = ImageKeys.pending(owner.value(), imageId);
        OptionalLong stored = storage.sizeOf(rawKey);
        if (stored.isEmpty()) {
            return rawUploadMissing(owner, imageId, started);
        }

        // A busy server throws MEDIA_PROCESSING_BUSY with a Retry-After. The client sees it, and this method does not
        // log it as well (code-quality.md#logging).
        permits.acquire();
        ImageDimensions dimensions;
        ProcessedImage processed;
        try {
            if (stored.getAsLong() != image.sizeBytes()) {
                throw new ImageRejectedException("The file is not the size that was declared");
            }
            Optional<byte[]> read = storage.read(rawKey);
            if (read.isEmpty()) {
                // Deleted while this Confirm waited for a permit (error 0044).
                return rawUploadMissing(owner, imageId, started);
            }
            byte[] raw = read.get();
            dimensions = processor.readDimensions(raw, image.contentType());
            requireWithinLimits(dimensions);
            processed = processor.process(raw, image.contentType());
        } catch (ImageRejectedException e) {
            records.discardPending(imageId);
            deleteRawUpload(imageId, rawKey);
            String reason =
                    Objects.requireNonNullElse(e.getMessage(), MediaErrorCode.MEDIA_IMAGE_REJECTED.description());
            log.info(
                    "Confirm image={} outcome=rejected reason=\"{}\" processingMs={}",
                    imageId,
                    reason,
                    elapsedMs(started));
            throw new DomainException(MediaErrorCode.MEDIA_IMAGE_REJECTED, reason);
        } finally {
            permits.release();
        }

        // A Confirm that finished while this one processed already published its sizes: do not write over them.
        // shortcut: this check is not atomic with the writes below, so a Confirm that wins in between can still be
        // overwritten; claim the Image (PENDING to PROCESSING) before publishing to close it (error log 20261219-1741).
        if (records.isConfirmed(imageId)) {
            log.info("Confirm image={} outcome=already-confirmed processingMs={}", imageId, elapsedMs(started));
            return imageUrls.of(imageId);
        }
        // The keys are deterministic, so a concurrent duplicate Confirm writes the same bytes to the same places.
        for (ImageSize size : ImageSize.values()) {
            storage.write(ImageKeys.image(imageId, size), WEBP, processed.bytes(size));
        }
        if (!records.markConfirmed(imageId, dimensions.width(), dimensions.height(), owner.value())
                && !records.isConfirmed(imageId)) {
            // The cleanup job deleted the row first: the sizes just written belong to no Image.
            for (ImageSize size : ImageSize.values()) {
                storage.delete(ImageKeys.image(imageId, size));
            }
            log.info("Confirm image={} outcome=gone processingMs={}", imageId, elapsedMs(started));
            throw new ResourceNotFoundException(
                    MediaErrorCode.MEDIA_IMAGE_NOT_FOUND, MediaErrorCode.MEDIA_IMAGE_NOT_FOUND.description());
        }
        deleteRawUpload(imageId, rawKey);
        log.info("Confirm image={} outcome=confirmed processingMs={}", imageId, elapsedMs(started));
        return imageUrls.of(imageId);
    }

    /**
     * Answers a Confirm whose raw upload is not in storage. Either it was never PUT, or something deleted it after the
     * row was read: a concurrent Confirm that finished (the Image is CONFIRMED, so 200 with the same body) or the
     * cleanup job (the row is gone, so 404).
     */
    private ImageResponse rawUploadMissing(UserId owner, UUID imageId, long started) {
        Optional<Snapshot> now = records.findOwned(imageId, owner.value());
        if (now.isEmpty()) {
            log.info("Confirm image={} outcome=gone processingMs={}", imageId, elapsedMs(started));
            throw new ResourceNotFoundException(
                    MediaErrorCode.MEDIA_IMAGE_NOT_FOUND, MediaErrorCode.MEDIA_IMAGE_NOT_FOUND.description());
        }
        if (now.get().status() == ImageStatus.CONFIRMED) {
            log.info("Confirm image={} outcome=already-confirmed processingMs={}", imageId, elapsedMs(started));
            return imageUrls.of(imageId);
        }
        log.info("Confirm image={} outcome=not-uploaded processingMs={}", imageId, elapsedMs(started));
        throw new DomainException(MediaErrorCode.MEDIA_IMAGE_NOT_UPLOADED);
    }

    private static long elapsedMs(long startedNanos) {
        return Duration.ofNanos(System.nanoTime() - startedNanos).toMillis();
    }

    private static void requireWithinLimits(ImageDimensions dimensions) {
        int shortEdge = Math.min(dimensions.width(), dimensions.height());
        int longEdge = Math.max(dimensions.width(), dimensions.height());
        if (shortEdge < MIN_EDGE || longEdge > MAX_EDGE) {
            throw new ImageRejectedException("Each side must be between " + MIN_EDGE + " and " + MAX_EDGE + " pixels");
        }
        if (dimensions.pixels() > MAX_PIXELS) {
            throw new ImageRejectedException("The picture must not exceed " + MAX_PIXELS / 1_000_000 + " megapixels");
        }
    }

    /** Best effort: the bucket's lifecycle rule removes a raw upload this misses. */
    private void deleteRawUpload(UUID imageId, String rawKey) {
        try {
            storage.delete(rawKey);
        } catch (RuntimeException e) {
            log.warn("Confirm image={} could not delete its raw upload", imageId, e);
        }
    }
}
