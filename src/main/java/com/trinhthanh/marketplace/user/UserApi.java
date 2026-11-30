package com.trinhthanh.marketplace.user;

import com.trinhthanh.marketplace.shared.id.UserId;

/** What other modules may ask of {@code user} synchronously. */
public interface UserApi {

    /**
     * Whether the User has proved they own their email (CONTEXT.md: Email verification). Checkout and seller
     * registration apply the gate with this and {@link UserErrorCode#USER_EMAIL_NOT_VERIFIED}. A User who does not
     * exist is not verified.
     */
    boolean isEmailVerified(UserId userId);
}
