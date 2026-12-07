/**
 * Identity: accounts, credentials, Sessions, Google links, email verification, password reset and admin account
 * management, with the {@code /api/v1/auth/**} filter chain. Owns the tables {@code users}, {@code user_roles},
 * {@code sessions}, {@code refresh_tokens}, {@code google_accounts}, {@code email_verification_codes} and
 * {@code password_reset_tokens} (persistence.md#table-ownership-map). Depends on {@code shared} and on {@code platform}
 * for the access token, rate limiting and the shared filter-chain setup. Addresses still live here until they move to
 * the {@code user} module.
 */
@NullMarked
@ApplicationModule(
        id = "identity",
        displayName = "Identity",
        allowedDependencies = {"shared", "platform"})
package com.trinhthanh.marketplace.identity;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
