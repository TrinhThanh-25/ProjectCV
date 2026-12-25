package com.trinhthanh.marketplace.review.exception;

import com.trinhthanh.marketplace.shared.error.ErrorCode;

/** The Review error codes (api.md#error-code-catalog). */
public enum ReviewErrorCode implements ErrorCode {
    REVIEW_NOT_FOUND(404, "There is no Review of yours with this ID."),
    REVIEW_ORDER_ITEM_NOT_FOUND(404, "There is no Order item of yours to review."),
    REVIEW_ALREADY_EXISTS(409, "You have already reviewed this item."),
    REVIEW_WINDOW_CLOSED(422, "The time to review this item has passed."),
    REVIEW_IMAGE_INVALID(422, "One or more images cannot be used.");

    private final int httpStatus;
    private final String description;

    ReviewErrorCode(int httpStatus, String description) {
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
