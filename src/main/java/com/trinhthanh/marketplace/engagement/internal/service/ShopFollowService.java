package com.trinhthanh.marketplace.engagement.internal.service;

import com.trinhthanh.marketplace.engagement.exception.EngagementErrorCode;
import com.trinhthanh.marketplace.engagement.internal.repository.ShopFollowRepository;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.shared.error.ResourceNotFoundException;
import com.trinhthanh.marketplace.shared.uuid.UuidV7;
import com.trinhthanh.marketplace.shop.api.ShopApi;
import com.trinhthanh.marketplace.shop.api.ShopSummary;
import com.trinhthanh.marketplace.shop.id.ShopId;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Changes to a User's Follows. Both calls are "make sure it is so": repeating one writes nothing and never fails. Each
 * write is one statement guarded by the row's status, so racing calls change a row once, without a lock.
 */
@Service
public class ShopFollowService {

    private final ShopFollowRepository follows;
    private final ShopApi shops;
    private final Clock clock;

    ShopFollowService(ShopFollowRepository follows, ShopApi shops, Clock clock) {
        this.follows = follows;
        this.shops = shops;
        this.clock = clock;
    }

    /**
     * Follows a Shop. One the User already follows is left as it is, even if it was deactivated since. Otherwise the
     * Shop must exist and be active.
     *
     * @throws ResourceNotFoundException with {@code ENGAGEMENT_SHOP_NOT_FOUND} if it is unknown or inactive
     */
    @Transactional
    public void follow(UserId user, UUID shopId) {
        if (follows.isFollowing(user.value(), shopId)) {
            return;
        }
        ShopSummary shop = shops.shops(List.of(new ShopId(shopId))).get(new ShopId(shopId));
        if (shop == null || !shop.active()) {
            throw new ResourceNotFoundException(EngagementErrorCode.ENGAGEMENT_SHOP_NOT_FOUND);
        }
        Instant now = clock.instant();
        follows.follow(UuidV7.at(now), user.value(), shopId, now);
    }

    /** Stops following a Shop; one the User does not follow is fine. */
    @Transactional
    public void unfollow(UserId user, UUID shopId) {
        follows.unfollow(user.value(), shopId, clock.instant());
    }
}
