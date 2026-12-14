/**
 * Image upload and storage: an upload slot, Confirm, and the three stored WebP sizes. Owns the table {@code images}.
 * Depends on {@code shared}, on {@code platform} for the slot rate limit (ADR-0033), and on {@code identity} for the
 * caller ({@code CurrentUserApi}) and the owner's {@code UserId}.
 */
@NullMarked
@ApplicationModule(
        id = "media",
        displayName = "Media",
        allowedDependencies = {"shared", "platform", "identity", "identity::events"})
package com.trinhthanh.marketplace.media;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
