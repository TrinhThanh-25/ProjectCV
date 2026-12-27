package com.trinhthanh.marketplace.media.internal.service;

import com.trinhthanh.marketplace.media.exception.MediaErrorCode;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * Caps how many Confirms decode and encode at once, so a burst cannot exhaust the VM's memory (media-upload spec,
 * Performance). A Confirm waits a while for a permit, then is told to retry.
 */
public class ProcessingPermits {

    private final Semaphore permits;
    private final Duration wait;

    public ProcessingPermits(int maxConcurrent, Duration wait) {
        this.permits = new Semaphore(maxConcurrent, true);
        this.wait = wait;
    }

    /** Takes a permit, waiting up to the configured time. The caller must {@link #release()} it. */
    public void acquire() {
        try {
            if (permits.tryAcquire(wait.toMillis(), TimeUnit.MILLISECONDS)) {
                return;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        long retryAfter = Math.max(1, wait.toSeconds());
        throw new DomainException(
                MediaErrorCode.MEDIA_PROCESSING_BUSY, Map.of("Retry-After", Long.toString(retryAfter)));
    }

    public void release() {
        permits.release();
    }
}
