package com.trinhthanh.marketplace.order.internal.entity.enums;

import static com.trinhthanh.marketplace.order.internal.entity.enums.OrderStatus.AWAITING_CONFIRMATION;
import static com.trinhthanh.marketplace.order.internal.entity.enums.OrderStatus.AWAITING_PAYMENT;
import static com.trinhthanh.marketplace.order.internal.entity.enums.OrderStatus.CANCELLED;
import static com.trinhthanh.marketplace.order.internal.entity.enums.OrderStatus.COMPLETED;
import static com.trinhthanh.marketplace.order.internal.entity.enums.OrderStatus.CONFIRMED;
import static com.trinhthanh.marketplace.order.internal.entity.enums.OrderStatus.EXPIRED;
import static com.trinhthanh.marketplace.order.internal.entity.enums.OrderStatus.SHIPPED;

/**
 * The rows of the spec's state machine after placing: each action starts from the statuses listed and ends in one
 * status. A Buyer's and a Seller's cancel are separate actions because they start from different statuses.
 */
public enum OrderAction {
    PAYMENT_SUCCEEDED(AWAITING_CONFIRMATION),
    EXPIRE(EXPIRED),
    CONFIRM(CONFIRMED),
    SHIP(SHIPPED),
    CONFIRM_RECEIPT(COMPLETED),
    AUTO_COMPLETE(COMPLETED),
    BUYER_CANCEL(CANCELLED),
    SELLER_CANCEL(CANCELLED);

    private final OrderStatus to;

    OrderAction(OrderStatus to) {
        this.to = to;
    }

    public boolean allowedFrom(OrderStatus status) {
        return switch (this) {
            case PAYMENT_SUCCEEDED, EXPIRE -> status == AWAITING_PAYMENT;
            case CONFIRM, BUYER_CANCEL -> status == AWAITING_CONFIRMATION;
            case SHIP -> status == CONFIRMED;
            case CONFIRM_RECEIPT, AUTO_COMPLETE -> status == SHIPPED;
            case SELLER_CANCEL -> status == AWAITING_CONFIRMATION || status == CONFIRMED;
        };
    }

    public OrderStatus to() {
        return to;
    }
}
