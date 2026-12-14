package com.trinhthanh.marketplace.identity.exception;

import com.trinhthanh.marketplace.shared.error.ErrorCode;

/** The {@code identity} module's error codes (api.md#error-code-catalog). A code is never reused for another meaning, and renamed only with the developer's approval (ADR-0019). */
public enum IdentityErrorCode implements ErrorCode {
    IDENTITY_EMAIL_TAKEN(409, "An account with this email already exists."),
    IDENTITY_INVALID_CREDENTIALS(401, "The email or the password is wrong."),
    IDENTITY_LOGIN_LOCKED(423, "Too many failed sign-in attempts. Try again later."),
    IDENTITY_REFRESH_TOKEN_INVALID(401, "The refresh token is missing, unknown, expired, revoked or already used."),
    IDENTITY_CURRENT_PASSWORD_INCORRECT(422, "The current password is wrong."),
    IDENTITY_SESSION_NOT_FOUND(404, "The session does not exist."),
    IDENTITY_ACCOUNT_SUSPENDED(403, "This account is suspended."),
    IDENTITY_USER_NOT_FOUND(404, "The user does not exist."),
    IDENTITY_ALREADY_SUSPENDED(409, "The user is already suspended."),
    IDENTITY_NOT_SUSPENDED(409, "The user is not suspended."),
    IDENTITY_ADMIN_NOT_SUSPENDABLE(422, "An admin cannot be suspended."),
    IDENTITY_EMAIL_NOT_VERIFIED(403, "The email address is not verified yet."),
    IDENTITY_EMAIL_ALREADY_VERIFIED(409, "The email address is already verified."),
    IDENTITY_VERIFICATION_CODE_INVALID(422, "The verification code is wrong."),
    IDENTITY_VERIFICATION_CODE_EXPIRED(
            422, "The verification code has expired, was replaced, was used up by wrong tries or was never sent."),
    IDENTITY_RESET_TOKEN_INVALID(422, "The reset link is unknown, expired, already used or replaced by a newer one."),
    IDENTITY_GOOGLE_TOKEN_INVALID(
            401, "The Google ID token is malformed, wrongly signed, from another issuer, for another app or expired."),
    IDENTITY_GOOGLE_EMAIL_NOT_VERIFIED(403, "Google has not verified the email address of this Google account."),
    IDENTITY_GOOGLE_ACCOUNT_CONFLICT(
            409, "The account with this email is already linked to a different Google account."),
    IDENTITY_GOOGLE_UNAVAILABLE(503, "Google sign-in is unavailable right now. Try again later or use your password."),
    IDENTITY_PASSWORD_NOT_SET(422, "This account has no password. Use a password reset to set one."),
    IDENTITY_EMAIL_UNCHANGED(422, "The new email address is the one the account already has.");

    private final int httpStatus;
    private final String description;

    IdentityErrorCode(int httpStatus, String description) {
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
