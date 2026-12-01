package com.trinhthanh.marketplace.media.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.trinhthanh.marketplace.media.internal.integration.ImageStorage;
import com.trinhthanh.marketplace.media.internal.repository.ImageRepository.DiscardedImage;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The cleanup job's handling of a storage failure (media-upload issue 07): the batch carries on. */
class PendingImageCleanupServiceTest {

    private static DiscardedImage image(UUID id, UUID owner) {
        DiscardedImage image = mock(DiscardedImage.class);
        when(image.getId()).thenReturn(id);
        when(image.getOwnerId()).thenReturn(owner);
        return image;
    }

    @Test
    @DisplayName("A storage failure on one raw object does not stop the batch")
    void storageFailureDoesNotStopTheBatch() {
        UUID ownerA = UUID.randomUUID();
        UUID ownerB = UUID.randomUUID();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        StaleImageBatches batches = mock(StaleImageBatches.class);
        List<DiscardedImage> discarded = List.of(image(first, ownerA), image(second, ownerB));
        when(batches.deleteBatch(any(), anyInt())).thenReturn(discarded);
        ImageStorage storage = mock(ImageStorage.class);
        doThrow(new IllegalStateException("S3 is down")).when(storage).delete(ImageKeys.pending(ownerA, first));
        var job = new PendingImageCleanupService(
                batches,
                storage,
                Clock.fixed(Instant.parse("2026-12-01T00:00:00Z"), ZoneOffset.UTC),
                new PendingImageSettings(Duration.ofHours(24)));

        int removed = job.discardStale();

        assertThat(removed).isEqualTo(2);
        verify(storage).delete(ImageKeys.pending(ownerB, second));
    }
}
