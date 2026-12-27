package com.trinhthanh.marketplace.storefront.exception;

import com.trinhthanh.marketplace.shared.error.ErrorCode;

/** The {@code storefront} module's error codes (api.md#error-code-catalog). Never renamed or reused. */
public enum StorefrontErrorCode implements ErrorCode {
    STOREFRONT_PRODUCT_NOT_FOUND(404, "No such Product."),
    STOREFRONT_SHOP_NOT_FOUND(404, "No such Shop.");

    private final int httpStatus;
    private final String description;

    StorefrontErrorCode(int httpStatus, String description) {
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
