package com.trinhthanh.marketplace.identity;

import com.trinhthanh.marketplace.shared.error.ErrorCode;

/** The address error codes (api.md#error-code-catalog). They move to the {@code user} module with the Addresses (identity-module ticket 04). */
public enum UserErrorCode implements ErrorCode {
    USER_ADDRESS_NOT_FOUND(404, "The address does not exist."),
    USER_ADDRESS_LIMIT_REACHED(422, "You have saved the most addresses allowed. Delete one before saving another."),
    USER_ADDRESS_DEFAULT_CONFLICT(
            409, "Your default address was changed by another request at the same time. Reload and try again.");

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
