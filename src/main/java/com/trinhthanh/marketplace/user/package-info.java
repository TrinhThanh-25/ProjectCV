/**
 * The User's own data that is not an account: today the saved Addresses, with the public {@code AddressApi} that
 * checkout uses to copy one. Owns the table {@code addresses}. Depends on {@code shared} and on {@code identity}
 * through its public root package only ({@code UserId}, which is in the {@code events} named interface, {@code UserLockApi}, {@code CurrentUserApi}). It
 * also owns the Profile endpoints, which read and write the Profile through {@code ProfileApi} ({@code identity::profile}) and check an Avatar Image through {@code MediaApi}.
 */
@NullMarked
@ApplicationModule(
        id = "user",
        displayName = "User",
        allowedDependencies = {"shared", "identity", "identity::events", "identity::profile", "media"})
package com.trinhthanh.marketplace.user;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
