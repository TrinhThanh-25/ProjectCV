package com.trinhthanh.marketplace.engagement.internal.web.buyer.response;

import com.trinhthanh.marketplace.engagement.internal.service.FollowedShopView;
import com.trinhthanh.marketplace.shared.image.ImageResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One followed Shop. It carries no Shop status and no owner's ID. */
public record FollowedShopResponse(
        UUID shopId, String slug, String name, @Nullable ImageResponse logo, Instant followedAt) {

    public static FollowedShopResponse from(FollowedShopView view, ImageUrls imageUrls) {
        return new FollowedShopResponse(
                view.shopId(), view.slug(), view.name(), imageUrls.ofNullable(view.logoImageId()), view.followedAt());
    }
}
