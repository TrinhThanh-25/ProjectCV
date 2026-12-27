/**
 * Image upload and storage: an upload slot, Confirm, and the three stored WebP sizes. Owns the table {@code images}.
 * Depends on {@code shared}, on {@code platform} for the slot rate limit (ADR-0033), and on {@code identity} for the
 * caller ({@code identity::api}) and the owner's {@code UserId} ({@code identity::id}).
 */
@NullMarked
@ApplicationModule(
        id = "media",
        displayName = "Media",
        allowedDependencies = {"shared", "platform::api", "identity::api", "identity::id"})
package com.trinhthanh.marketplace.media;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
