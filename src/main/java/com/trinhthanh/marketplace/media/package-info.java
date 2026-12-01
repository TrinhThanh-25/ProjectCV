/**
 * Image upload and storage: an upload slot, Confirm, and the three stored WebP sizes. Owns schema {@code media}.
 * Depends on {@code shared}, and on {@code platform} for the slot rate limit (ADR-0033).
 */
@NullMarked
@ApplicationModule(
        id = "media",
        displayName = "Media",
        allowedDependencies = {"shared", "platform"})
package com.trinhthanh.marketplace.media;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
