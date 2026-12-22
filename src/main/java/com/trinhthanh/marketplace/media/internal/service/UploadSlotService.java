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

    private final ImageRecords records;
    private final ImageStorage storage;
    private final Clock clock;
    private final RateLimitApi rateLimits;
    private final Duration presignTtl;
    private final IdempotencyApi idempotency;
    private final TransactionTemplate tx;

    public UploadSlotService(
            ImageRecords records,
            ImageStorage storage,
            Clock clock,
            RateLimitApi rateLimits,
            UploadSlotSettings settings,
            IdempotencyApi idempotency,
            TransactionTemplate tx) {
        rateLimits.requireConfigured(java.util.List.of(SLOT_LIMIT));
        this.idempotency = idempotency;
        this.tx = tx;
        this.records = records;
        this.rateLimits = rateLimits;
        this.storage = storage;
        this.clock = clock;
        this.presignTtl = settings.presignTtl();
    }

    /**
     * With a key, a retry answers the same Image and the same slot while its URL is live; once the URL has expired it
     * answers the same Image with a freshly presigned one.
     */
    public UploadSlotView issue(UserId owner, String contentType, int sizeBytes, @Nullable IdempotentRequest key) {
        rateLimits.check(SLOT_LIMIT, owner.value().toString());
        if (key == null) {
            return create(owner, contentType, sizeBytes);
        }
        UploadSlotView slot = Objects.requireNonNull(tx.execute(status -> idempotency.execute(
                IdempotencyApi.scope(owner.value(), "images"),
                key,
                UploadSlotView.class,
                () -> create(owner, contentType, sizeBytes))));
        return slot.expiresAt().isAfter(clock.instant())
                ? slot
                : presign(owner, slot.imageId(), contentType, sizeBytes);
    }

    private UploadSlotView create(UserId owner, String contentType, int sizeBytes) {
        return presign(owner, records.register(owner.value(), contentType, sizeBytes), contentType, sizeBytes);
    }

    private UploadSlotView presign(UserId owner, UUID imageId, String contentType, int sizeBytes) {
        Instant expiresAt = clock.instant().plus(presignTtl);
        PresignedUpload upload =
                storage.presignUpload(ImageKeys.pending(owner.value(), imageId), contentType, sizeBytes, presignTtl);
        return new UploadSlotView(imageId, upload.url(), upload.requiredHeaders(), expiresAt);
    }
}
