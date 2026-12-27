package com.trinhthanh.marketplace.order.internal.service;

import com.trinhthanh.marketplace.order.internal.entity.enums.CancelReason;

/** Why a Seller cancels: the reasons the Seller's endpoint accepts. */
public enum SellerCancelReason {
    OUT_OF_STOCK(CancelReason.OUT_OF_STOCK),
    CANNOT_SHIP_TO_ADDRESS(CancelReason.CANNOT_SHIP_TO_ADDRESS),
    BUYER_REQUEST(CancelReason.BUYER_REQUEST),
    OTHER(CancelReason.OTHER);

    private final CancelReason reason;

    SellerCancelReason(CancelReason reason) {
        this.reason = reason;
    }

    public CancelReason reason() {
        return reason;
    }
}
