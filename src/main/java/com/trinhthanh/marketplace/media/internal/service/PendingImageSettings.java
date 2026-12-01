package com.trinhthanh.marketplace.media.internal.service;

import java.time.Duration;

/**
 * What the cleanup job needs from configuration, as plain values: a service never reads {@code config}.
 *
 * @param pendingTtl how long a PENDING Image may live before it is discarded
 */
public record PendingImageSettings(Duration pendingTtl) {}
