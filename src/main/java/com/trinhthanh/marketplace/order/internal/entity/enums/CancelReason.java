package com.trinhthanh.marketplace.order.internal.entity.enums;

/**
 * Why an Order was cancelled: the Buyer's reasons and the Seller's reasons together, as the {@code cancel_reason}
 * column stores them. Each side's endpoint accepts only its own subset (the spec's state machine).
 */
public enum CancelReason {
    CHANGED_MIND,
    ORDERED_BY_MISTAKE,
    FOUND_CHEAPER,
    OUT_OF_STOCK,
    CANNOT_SHIP_TO_ADDRESS,
    BUYER_REQUEST,
    OTHER
}
