package com.trinhthanh.marketplace.order.internal.entity.enums;

/** Where an Order stands in its lifecycle (the spec's state machine). */
public enum OrderStatus {
    AWAITING_PAYMENT,
    AWAITING_CONFIRMATION,
    CONFIRMED,
    SHIPPED,
    COMPLETED,
    CANCELLED,
    EXPIRED
}
