package com.trinhthanh.marketplace.order.exception;

import com.trinhthanh.marketplace.shared.error.ErrorCode;

/** The Order error codes (api.md#error-code-catalog). */
public enum OrderErrorCode implements ErrorCode {
    ORDER_NO_SELECTED_ITEMS(422, "Select at least one Cart item to check out."),
    ORDER_ITEMS_UNAVAILABLE(422, "Some selected items cannot be bought."),
    ORDER_OWN_PRODUCT(422, "You cannot buy from your own Shop."),
    ORDER_VOUCHER_INELIGIBLE(422, "An applied Voucher no longer qualifies."),
    ORDER_ADDRESS_NOT_FOUND(422, "The Address does not exist."),
    ORDER_NOT_FOUND(404, "The Order does not exist."),
    ORDER_INVALID_TRANSITION(409, "The Order is not in a status that allows this action.");

    private final int httpStatus;
    private final String description;

    OrderErrorCode(int httpStatus, String description) {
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
