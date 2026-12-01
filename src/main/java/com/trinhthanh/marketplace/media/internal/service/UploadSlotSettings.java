package com.trinhthanh.marketplace.media.internal.service;

import java.time.Duration;

/**
 * What the upload slot service needs from configuration, as plain values: a service never reads {@code config}.
 *
 * @param presignTtl how long a presigned PUT URL stays valid
 * @param maxPending how many PENDING Images a User may hold before a new slot is refused
 */
public record UploadSlotSettings(Duration presignTtl, int maxPending) {}
