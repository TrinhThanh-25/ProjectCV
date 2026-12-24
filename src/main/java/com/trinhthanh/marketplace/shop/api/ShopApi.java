package com.trinhthanh.marketplace.shop.api;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.shop.id.ShopId;
import java.util.Collection;
import java.util.Map;

/** What other modules may ask of {@code shop} synchronously. */
public interface ShopApi {

    /**
     * The Shop the User owns.
     *
     * @throws com.trinhthanh.marketplace.shared.error.ResourceNotFoundException with {@code SHOP_NOT_FOUND} if the User has no Shop
     */
    SellerShop sellerShop(UserId owner);

    /**
     * The ID of the {@code ACTIVE} Shop with this Slug: the Shop page's rule, in one query.
     *
     * @throws com.trinhthanh.marketplace.shared.error.ResourceNotFoundException with {@code SHOP_NOT_FOUND} if no
     *     Shop has the Slug or it is not {@code ACTIVE}
     */
    ShopId publicShop(String slug);

    /** Each listed Shop's summary, in one query. An unknown ID is absent from the map. */
    Map<ShopId, ShopSummary> shops(Collection<ShopId> ids);
}
