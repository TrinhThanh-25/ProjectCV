package com.trinhthanh.marketplace.inventory.exception;

import com.trinhthanh.marketplace.shared.error.ErrorCode;

/** The {@code inventory} module's error codes (api.md#error-code-catalog). Never renamed or reused for another meaning. */
public enum InventoryErrorCode implements ErrorCode {
    INVENTORY_ON_HAND_BELOW_RESERVED(409, "The On-hand quantity is below the quantity held by Reservations."),
    INVENTORY_INSUFFICIENT_STOCK(409, "There is not enough stock left for an item.");

    private final int httpStatus;
    private final String description;

    InventoryErrorCode(int httpStatus, String description) {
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
