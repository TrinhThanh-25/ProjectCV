package com.trinhthanh.marketplace.shop.internal.web.admin.response;

import com.trinhthanh.marketplace.shop.internal.service.ShopView;
import java.time.Instant;
import java.util.UUID;

/** One row of the Admin Shop list. */
public record AdminShopResponse(UUID id, String name, String slug, String status, UUID ownerId, Instant createdAt) {

    public static AdminShopResponse from(ShopView view) {
        return new AdminShopResponse(
                view.id(), view.name(), view.slug(), view.status(), view.ownerId(), view.createdAt());
    }
}
