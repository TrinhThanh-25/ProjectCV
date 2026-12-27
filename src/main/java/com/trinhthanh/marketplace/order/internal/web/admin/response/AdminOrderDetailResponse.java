package com.trinhthanh.marketplace.order.internal.web.admin.response;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.trinhthanh.marketplace.order.internal.service.AdminOrderDetailView;
import com.trinhthanh.marketplace.order.internal.web.buyer.response.OrderDetailResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import java.util.UUID;

/** One Order as an Admin sees it: the Buyer's view of it plus the Buyer's User ID. */
public record AdminOrderDetailResponse(
        UUID buyerId, @JsonUnwrapped OrderDetailResponse order) {

    public static AdminOrderDetailResponse from(AdminOrderDetailView view, ImageUrls imageUrls) {
        return new AdminOrderDetailResponse(view.buyerId(), OrderDetailResponse.from(view.order(), imageUrls));
    }
}
