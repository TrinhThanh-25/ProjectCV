package com.trinhthanh.marketplace.order.internal.service;

import com.trinhthanh.marketplace.order.internal.entity.enums.CancelReason;

/** Why a Buyer cancels: the reasons the Buyer's endpoint accepts. */
public enum BuyerCancelReason {
    CHANGED_MIND(CancelReason.CHANGED_MIND),
    ORDERED_BY_MISTAKE(CancelReason.ORDERED_BY_MISTAKE),
    FOUND_CHEAPER(CancelReason.FOUND_CHEAPER),
    OTHER(CancelReason.OTHER);

    private final CancelReason reason;

    BuyerCancelReason(CancelReason reason) {
        this.reason = reason;
    }

    public CancelReason reason() {
        return reason;
    }
}
