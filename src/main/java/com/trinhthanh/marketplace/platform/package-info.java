/**
 * Request pipeline and app-wide infrastructure (ADR-0013): the management, docs and deny-all security filter chains,
 * global Problem Details handling, CORS, request limits, the OpenAPI contract plumbing, and the tables {@code
 * event_publication} and {@code shedlock}. Knows no account type: the access token is {@code identity}'s. Depends only
 * on {@code shared}.
 */
@NullMarked
@ApplicationModule(
        id = "platform",
        displayName = "Platform",
        allowedDependencies = {"shared"})
package com.trinhthanh.marketplace.platform;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
