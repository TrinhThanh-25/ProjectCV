package com.trinhthanh.marketplace.identity;

import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.modulith.NamedInterface;

/**
 * Reads and writes a User's Profile, which {@code identity} stores on the {@code users} row. Only {@code user} may call
 * it (architecture.md#modules): {@code user} owns the Profile endpoints, and this interface trusts its caller to have
 * validated what it passes. {@code IdentityBoundariesTest} fails the build if any other module depends on it.
 */
@NamedInterface("profile")
public interface ProfileApi {

    /**
     * The User's Profile.
     *
     * @throws com.trinhthanh.marketplace.shared.error.DomainException with
     *     {@link IdentityErrorCode#IDENTITY_USER_NOT_FOUND} when no such User exists
     */
    ProfileView profileOf(UserId userId);

    /**
     * Stores the display name, trimmed. The caller has already checked that it is 1 to 100 characters. The last write
     * wins: there is no version check.
     *
     * @throws com.trinhthanh.marketplace.shared.error.DomainException with
     *     {@link IdentityErrorCode#IDENTITY_USER_NOT_FOUND} when no such User exists
     */
    void rename(UserId userId, String displayName);

    /**
     * Stores the Avatar Image ID, or clears the Avatar on null. The caller has already checked the Image with
     * {@code MediaApi.requireUsable}: this method does not, because {@code identity} cannot depend on {@code media}.
     * That trust is why only {@code user} may call it. The last write wins, and a replaced Image is never deleted.
     *
     * @throws com.trinhthanh.marketplace.shared.error.DomainException with
     *     {@link IdentityErrorCode#IDENTITY_USER_NOT_FOUND} when no such User exists
     */
    void changeAvatar(UserId userId, @Nullable UUID imageId);
}
