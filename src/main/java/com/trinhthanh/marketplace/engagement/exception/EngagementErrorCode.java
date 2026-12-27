package com.trinhthanh.marketplace.engagement.exception;

import com.trinhthanh.marketplace.shared.error.ErrorCode;

/** The Wishlist and Follow error codes (api.md#error-code-catalog). */
public enum EngagementErrorCode implements ErrorCode {
    ENGAGEMENT_PRODUCT_NOT_FOUND(404, "The Product does not exist."),
    ENGAGEMENT_SHOP_NOT_FOUND(404, "The Shop does not exist."),
    ENGAGEMENT_OWN_SHOP(422, "A Seller cannot follow their own Shop.");

    private final int httpStatus;
    private final String description;

    EngagementErrorCode(int httpStatus, String description) {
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
