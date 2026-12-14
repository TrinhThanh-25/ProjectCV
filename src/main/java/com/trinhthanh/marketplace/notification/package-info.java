/**
 * Transactional email: it reacts to events from other modules and sends the matching Vietnamese email. It has its own
 * Recipient directory and no public API, because nothing calls it. Depends on {@code identity}'s events only
 * ({@code identity::event}, and {@code identity::id} for the {@code UserId} they carry; architecture.md#modules).
 */
@NullMarked
@ApplicationModule(
        id = "notification",
        displayName = "Notification",
        allowedDependencies = {"shared", "identity::event", "identity::id"})
package com.trinhthanh.marketplace.notification;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
