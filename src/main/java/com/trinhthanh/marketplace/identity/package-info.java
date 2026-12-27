/**
 * Identity: accounts, credentials, Sessions, Google links, email verification, password reset and admin account
 * management, with the {@code /api/v1/auth/**} and audience filter chains and the access token. Owns the tables {@code users}, {@code user_roles},
 * {@code sessions}, {@code refresh_tokens}, {@code google_accounts}, {@code email_verification_codes},
 * {@code email_change_codes} and {@code password_reset_tokens} (persistence.md#table-ownership-map). Depends on {@code shared} and on {@code platform}
 * for rate limiting and the shared filter-chain setup ({@code platform::api}), and on no other module. Its public types
 * live in the named interfaces {@code api}, {@code profile}, {@code profile-read}, {@code event}, {@code id} and {@code exception}; the root
 * package holds only this file (architecture.md#module-structure).
 */
@NullMarked
@ApplicationModule(
        id = "identity",
        displayName = "Identity",
        allowedDependencies = {"shared", "platform::api"})
package com.trinhthanh.marketplace.identity;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
