package com.trinhthanh.marketplace.cart.exception;

import com.trinhthanh.marketplace.shared.error.ErrorCode;

/** The Cart error codes (api.md#error-code-catalog). */
public enum CartErrorCode implements ErrorCode {
    CART_ITEM_NOT_FOUND(404, "The Cart item does not exist."),
    CART_VARIANT_UNAVAILABLE(422, "This item cannot be bought."),
    CART_VARIANT_OUT_OF_STOCK(422, "This item is out of stock."),
    CART_QUANTITY_EXCEEDS_STOCK(422, "There is not enough stock for that quantity."),
    CART_OWN_PRODUCT(422, "You cannot buy from your own Shop."),
    CART_VARIANT_OF_OTHER_PRODUCT(422, "That Variant does not belong to this Product."),
    CART_FULL(422, "Your Cart is full. Remove an item before adding another."),
    CART_SHOP_NOT_IN_CART(422, "You have no item from this Shop in your Cart.");

    private final int httpStatus;
    private final String description;

    CartErrorCode(int httpStatus, String description) {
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
