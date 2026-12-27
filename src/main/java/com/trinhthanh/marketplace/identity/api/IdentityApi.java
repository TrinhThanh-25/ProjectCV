package com.trinhthanh.marketplace.identity.api;

import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.id.UserId;

/** What other modules may ask of {@code identity} synchronously. */
public interface IdentityApi {

    /**
     * Whether the User has proved they own their email (CONTEXT.md: Email verification). Checkout and seller
     * registration apply the gate with this and {@link IdentityErrorCode#IDENTITY_EMAIL_NOT_VERIFIED}. A User who does not
     * exist is not verified.
     */
    boolean isEmailVerified(UserId userId);
}
