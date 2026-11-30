/**
 * Request pipeline and app-wide infrastructure (ADR-0013): the main security filter chain, the {@code CurrentUser}
 * implementation, global Problem Details handling, CORS, request limits, the OpenAPI contract plumbing, and the
 * {@code platform} schema (event publication registry and ShedLock). Depends only on {@code shared}.
 */
@NullMarked
@ApplicationModule(
        id = "platform",
        displayName = "Platform",
        allowedDependencies = {"shared"})
package com.trinhthanh.marketplace.platform;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
