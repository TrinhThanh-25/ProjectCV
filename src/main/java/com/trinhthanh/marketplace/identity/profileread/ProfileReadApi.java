package com.trinhthanh.marketplace.identity.profileread;

import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.id.UserId;

/** Reads a User's Profile, which {@code identity} stores on the {@code users} row. Read-only, so any module may call it. */
public interface ProfileReadApi {

    /**
     * The User's Profile.
     *
     * @throws com.trinhthanh.marketplace.shared.error.DomainException with
     *     {@link IdentityErrorCode#IDENTITY_USER_NOT_FOUND} when no such User exists
     */
    ProfileView profileOf(UserId userId);
}
