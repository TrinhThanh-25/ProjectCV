package com.trinhthanh.marketplace.shop.api;

import com.trinhthanh.marketplace.identity.id.UserId;

/** What other modules may ask of {@code shop} synchronously. */
public interface ShopApi {

    /**
     * The Shop the User owns.
     *
     * @throws com.trinhthanh.marketplace.shared.error.ResourceNotFoundException with {@code SHOP_NOT_FOUND} if the User has no Shop
     */
    SellerShop sellerShop(UserId owner);
}
