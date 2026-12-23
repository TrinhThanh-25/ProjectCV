package com.trinhthanh.marketplace.cart.internal.service;

/** Why a Cart item cannot be bought, in the order the reasons are checked: the one the Buyer can't fix comes first. */
public enum UnavailableReason {
    PRODUCT_UNAVAILABLE,
    SHOP_UNAVAILABLE,
    OUT_OF_STOCK,
    EXCEEDS_STOCK
}
