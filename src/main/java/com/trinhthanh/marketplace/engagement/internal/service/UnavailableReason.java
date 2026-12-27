package com.trinhthanh.marketplace.engagement.internal.service;

/** Why a saved Product cannot be bought, in the order the reasons are checked: the one the Buyer can't fix comes first. */
public enum UnavailableReason {
    PRODUCT_UNAVAILABLE,
    SHOP_UNAVAILABLE,
    OUT_OF_STOCK
}
