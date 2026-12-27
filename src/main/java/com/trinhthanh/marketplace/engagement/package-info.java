/**
 * What a Buyer keeps for later: the Wishlist, Products saved to come back to, and the Shops they follow. Owns the tables
 * {@code wishlist_items} and {@code shop_follows}. Depends on {@code shared}, on {@code identity::api} and {@code identity::id} (the caller), on {@code catalog::api}
 * (the saved Products' current details), on {@code shop::api} and {@code shop::id} (whether a Shop to follow is active and
 * the Wishlist's Shop names) and on {@code inventory::api} (whether a Variant can still be bought). It never reads {@code storefront}:
 * that is events only and may lag.
 */
@NullMarked
@ApplicationModule(
        id = "engagement",
        displayName = "Engagement",
        allowedDependencies = {
            "shared",
            "identity::api",
            "identity::id",
            "catalog::api",
            "shop::api",
            "shop::id",
            "inventory::api"
        })
package com.trinhthanh.marketplace.engagement;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
