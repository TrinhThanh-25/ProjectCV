/**
 * What Buyers see: Product pages (and, in later tickets, Shop pages and the Product list) read from {@code storefront}'s
 * own copy of {@code catalog}'s and {@code shop}'s data, kept up to date by their snapshot events (ADR-0014). Owns the
 * tables {@code storefront_products}, {@code storefront_product_options}, {@code storefront_product_option_values},
 * {@code storefront_variants} and {@code storefront_shops} and {@code storefront_stocks} and {@code storefront_shop_follows}. Events only: depends on {@code shared} and on
 * {@code catalog::event}, {@code shop::event}, {@code inventory::event} and
 * {@code engagement::event} and on {@code identity::id} for the {@code UserId} the Follow event carries. No module depends on it.
 */
@NullMarked
@ApplicationModule(
        id = "storefront",
        displayName = "Storefront",
        allowedDependencies = {
            "shared",
            "catalog::event",
            "shop::event",
            "inventory::event",
            "review::event",
            "engagement::event",
            "identity::id",
            "shop::id"
        })
package com.trinhthanh.marketplace.storefront;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
