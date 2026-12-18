package com.trinhthanh.marketplace.media.internal.service;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.media.internal.integration.ImageStorage;
import com.trinhthanh.marketplace.media.internal.integration.PresignedUpload;
import com.trinhthanh.marketplace.platform.api.IdempotencyApi;
import com.trinhthanh.marketplace.platform.api.IdempotentRequest;
import com.trinhthanh.marketplace.platform.api.RateLimitApi;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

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
    private final IdempotencyApi idempotency;
    private final TransactionTemplate tx;

    public UploadSlotService(
            PendingImageService pendingImages,
            ImageStorage storage,
            Clock clock,
            RateLimitApi rateLimits,
            UploadSlotSettings settings,
            IdempotencyApi idempotency,
            TransactionTemplate tx) {
        this.idempotency = idempotency;
        this.tx = tx;
        this.pendingImages = pendingImages;
        this.rateLimits = rateLimits;
        this.storage = storage;
        this.clock = clock;
        this.presignTtl = settings.presignTtl();
    }

    /**
     * With a key, a retry answers the same Image and presigns a fresh URL: only the id is stored, never the URL, which
     * is a credential and may have expired.
     */
    public UploadSlotView issue(UserId owner, String contentType, int sizeBytes, @Nullable IdempotentRequest key) {
        rateLimits.check(SLOT_LIMIT, owner.value().toString());
        UUID imageId = key == null
                ? pendingImages.register(owner.value(), contentType, sizeBytes)
                : Objects.requireNonNull(tx.execute(status -> idempotency.execute(
                        IdempotencyApi.scope(owner.value(), "images"),
                        key,
                        UUID.class,
                        () -> pendingImages.register(owner.value(), contentType, sizeBytes))));
        Instant expiresAt = clock.instant().plus(presignTtl);
        PresignedUpload upload =
                storage.presignUpload(ImageKeys.pending(owner.value(), imageId), contentType, sizeBytes, presignTtl);
        return new UploadSlotView(imageId, upload.url(), upload.requiredHeaders(), expiresAt);
    }
}
