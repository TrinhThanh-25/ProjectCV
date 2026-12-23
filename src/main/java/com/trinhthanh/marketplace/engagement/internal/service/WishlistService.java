package com.trinhthanh.marketplace.engagement.internal.service;

import com.trinhthanh.marketplace.catalog.api.CatalogApi;
import com.trinhthanh.marketplace.catalog.api.WishlistProduct;
import com.trinhthanh.marketplace.engagement.exception.EngagementErrorCode;
import com.trinhthanh.marketplace.engagement.internal.repository.WishlistItemRepository;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.shared.error.ResourceNotFoundException;
import com.trinhthanh.marketplace.shared.uuid.UuidV7;
import com.trinhthanh.marketplace.shop.api.ShopApi;
import com.trinhthanh.marketplace.shop.api.ShopSummary;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Changes to a User's Wishlist. Both calls are "make sure it is there" and "make sure it is gone": repeating one writes
 * nothing and never fails. Nothing here logs the Wishlist's contents.
 */
@Service
public class WishlistService {

    private final WishlistItemRepository items;
    private final CatalogApi catalog;
    private final ShopApi shops;
    private final Clock clock;

    WishlistService(WishlistItemRepository items, CatalogApi catalog, ShopApi shops, Clock clock) {
        this.items = items;
        this.catalog = catalog;
        this.shops = shops;
        this.clock = clock;
    }

    /**
     * Saves a Product. One the User already saved is left as it is, even if it was hidden since. Otherwise the Product
     * must be {@code ACTIVE} with an active Shop. That check is advisory: a Product hidden before the insert is simply
     * saved and shows as flagged. The insert is {@code ON CONFLICT DO NOTHING}, so parallel saves leave one row.
     *
     * @throws ResourceNotFoundException with {@code ENGAGEMENT_PRODUCT_NOT_FOUND} if it is unknown or not visible
     */
    @Transactional
    public void add(UserId user, UUID productId) {
        if (items.existsByUserIdAndProductId(user.value(), productId)) {
            return;
        }
        WishlistProduct product = catalog.wishlistProducts(List.of(productId)).get(productId);
        ShopSummary shop =
                product == null ? null : shops.shops(List.of(product.shopId())).get(product.shopId());
        if (product == null || !product.active() || shop == null || !shop.active()) {
            throw new ResourceNotFoundException(EngagementErrorCode.ENGAGEMENT_PRODUCT_NOT_FOUND);
        }
        Instant now = clock.instant();
        items.saveIfAbsent(UuidV7.at(now), user.value(), productId, now);
    }

    /** Removes a Product from the Wishlist; one that is not there is fine. */
    @Transactional
    public void remove(UserId user, UUID productId) {
        items.deleteByUser(user.value(), productId);
    }
}
