package com.trinhthanh.marketplace.shop.exception;

import com.trinhthanh.marketplace.shared.error.ErrorCode;

/** The Shop error codes (api.md#error-code-catalog). */
public enum ShopErrorCode implements ErrorCode {
    SHOP_NOT_FOUND(404, "You have no Shop yet."),
    SHOP_ALREADY_EXISTS(409, "You already have a Shop."),
    SHOP_NAME_TAKEN(409, "Another Shop already uses this name. Choose a different one.");

    private final int httpStatus;
    private final String description;

    ShopErrorCode(int httpStatus, String description) {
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
