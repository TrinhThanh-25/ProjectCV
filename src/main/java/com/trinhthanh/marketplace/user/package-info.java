/**
 * Accounts and authentication: registration, login, refresh-token rotation, Sessions, change password and login
 * lockout, with the {@code /api/v1/auth/**} filter chain. Owns schema {@code identity}. Depends on {@code shared} and
 * on {@code platform} for the access token, rate limiting and the shared filter-chain setup (ADR-0025).
 */
@NullMarked
@ApplicationModule(
        id = "user",
        displayName = "User",
        allowedDependencies = {"shared", "platform"})
package com.trinhthanh.marketplace.user;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
