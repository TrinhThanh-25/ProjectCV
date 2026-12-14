package com.trinhthanh.marketplace.media.internal.service;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.media.internal.integration.ImageStorage;
import com.trinhthanh.marketplace.media.internal.integration.PresignedUpload;
import com.trinhthanh.marketplace.platform.api.RateLimitApi;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Issues an upload slot: records a PENDING Image, then presigns the PUT. Not transactional: the row is committed
 * first, and the S3 call runs outside any transaction (transactions.md). Nothing here logs the presigned URL.
 */
@Service
public class UploadSlotService {

    /** The entry of {@code marketplace.rate-limit.limits} that holds the per-User slot limit. */
    private static final String SLOT_LIMIT = "image-slot-user";

    private final PendingImageService pendingImages;
    private final ImageStorage storage;
    private final Clock clock;
    private final RateLimitApi rateLimits;
    private final Duration presignTtl;

    public UploadSlotService(
            PendingImageService pendingImages,
            ImageStorage storage,
            Clock clock,
            RateLimitApi rateLimits,
            UploadSlotSettings settings) {
        this.pendingImages = pendingImages;
        this.rateLimits = rateLimits;
        this.storage = storage;
        this.clock = clock;
        this.presignTtl = settings.presignTtl();
    }

    public UploadSlotView issue(UserId owner, String contentType, int sizeBytes) {
        rateLimits.check(SLOT_LIMIT, owner.value().toString());
        UUID imageId = pendingImages.register(owner.value(), contentType, sizeBytes);
        Instant expiresAt = clock.instant().plus(presignTtl);
        PresignedUpload upload =
                storage.presignUpload(ImageKeys.pending(owner.value(), imageId), contentType, sizeBytes, presignTtl);
        return new UploadSlotView(imageId, upload.url(), upload.requiredHeaders(), expiresAt);
    }
}
