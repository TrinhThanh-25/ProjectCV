package com.trinhthanh.marketplace.user;

import com.trinhthanh.marketplace.shared.error.ErrorCode;

/** The {@code user} module's error codes (api.md#error-code-catalog). Never renamed or reused for another meaning. */
public enum UserErrorCode implements ErrorCode {
    USER_EMAIL_TAKEN(409, "An account with this email already exists."),
    USER_INVALID_CREDENTIALS(401, "The email or the password is wrong."),
    USER_LOGIN_LOCKED(423, "Too many failed sign-in attempts. Try again later."),
    USER_REFRESH_TOKEN_INVALID(401, "The refresh token is missing, unknown, expired, revoked or already used."),
    USER_CURRENT_PASSWORD_INCORRECT(422, "The current password is wrong."),
    USER_SESSION_NOT_FOUND(404, "The session does not exist."),
    USER_ACCOUNT_SUSPENDED(403, "This account is suspended."),
    USER_NOT_FOUND(404, "The user does not exist."),
    USER_ALREADY_SUSPENDED(409, "The user is already suspended."),
    USER_NOT_SUSPENDED(409, "The user is not suspended."),
    USER_ADMIN_NOT_SUSPENDABLE(422, "An admin cannot be suspended."),
    USER_ADDRESS_NOT_FOUND(404, "The address does not exist."),
    USER_ADDRESS_LIMIT_REACHED(422, "You have saved the most addresses allowed. Delete one before saving another."),
    USER_ADDRESS_DEFAULT_CONFLICT(
            409, "Your default address was changed by another request at the same time. Reload and try again."),
    USER_EMAIL_NOT_VERIFIED(403, "The email address is not verified yet."),
    USER_EMAIL_ALREADY_VERIFIED(409, "The email address is already verified."),
    USER_VERIFICATION_CODE_INVALID(422, "The verification code is wrong."),
    USER_VERIFICATION_CODE_EXPIRED(
            422, "The verification code has expired, was replaced, was used up by wrong tries or was never sent."),
    USER_RESET_TOKEN_INVALID(422, "The reset link is unknown, expired, already used or replaced by a newer one."),
    USER_GOOGLE_TOKEN_INVALID(
            401, "The Google ID token is malformed, wrongly signed, from another issuer, for another app or expired."),
    USER_GOOGLE_EMAIL_NOT_VERIFIED(403, "Google has not verified the email address of this Google account."),
    USER_GOOGLE_ACCOUNT_CONFLICT(409, "The account with this email is already linked to a different Google account."),
    USER_GOOGLE_UNAVAILABLE(503, "Google sign-in is unavailable right now. Try again later or use your password."),
    USER_PASSWORD_NOT_SET(422, "This account has no password. Use a password reset to set one.");

    private final int httpStatus;
    private final String description;

    UserErrorCode(int httpStatus, String description) {
        this.httpStatus = httpStatus;
        this.description = description;
    }

    @Override
    public int httpStatus() {
        return httpStatus;
    }

    @Override
    public String description() {
        return description;
    }
}
