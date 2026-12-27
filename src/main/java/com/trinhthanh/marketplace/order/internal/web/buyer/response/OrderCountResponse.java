package com.trinhthanh.marketplace.order.internal.web.buyer.response;

import com.trinhthanh.marketplace.order.internal.service.StatusCountView;

/** How many of the caller's Orders have this status. */
public record OrderCountResponse(String status, long count) {

    public static OrderCountResponse from(StatusCountView count) {
        return new OrderCountResponse(count.status(), count.count());
    }
}
