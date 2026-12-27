/**
 * The User's own data that is not an account: today the saved Addresses, with the public {@code AddressApi} that
 * checkout uses to copy one. Owns the table {@code addresses}. Depends on {@code shared} and on {@code identity} through
 * its named interfaces {@code identity::api} ({@code UserLockApi}, {@code CurrentUserApi}) and {@code identity::id}
 * ({@code UserId}). It also owns the Profile endpoints, which read and write the Profile through {@code ProfileApi}
 * ({@code identity::profile}) and {@code ProfileReadApi} ({@code identity::profile-read}) and check an Avatar Image through {@code MediaApi} ({@code media::api}).
 */
@NullMarked
@ApplicationModule(
        id = "user",
        displayName = "User",
        allowedDependencies = {
            "shared",
            "identity::api",
            "identity::id",
            "identity::profile",
            "identity::profile-read",
            "media::api"
        })
package com.trinhthanh.marketplace.user;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
