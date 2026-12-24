/**
 * The Buyer's Cart: Cart items, each a Variant with a quantity and a selection, grouped by Shop when shown. Owns the
 * table {@code cart_items}. Depends on {@code shared}, on {@code identity::api} and {@code identity::id} (the caller
 * and {@code UserLockApi}, which serialises every write on one Cart), on {@code catalog::api} (the Variants' names,
 * prices and Images), on {@code inventory::api} (what is available) and on {@code shop::api} and {@code shop::id}
 * (the Shops' names and whether they are active) and on {@code promotion::api} (what the applied vouchers save). It never reads {@code storefront}: that is events only and may lag. Exposes {@code cart::api}
 * ({@code CartApi}), which checkout calls inside its own transaction to read and remove the selected items.
 */
@NullMarked
@ApplicationModule(
        id = "cart",
        displayName = "Cart",
        allowedDependencies = {
            "shared",
            "identity::api",
            "identity::id",
            "catalog::api",
            "inventory::api",
            "shop::api",
            "shop::id",
            "promotion::api"
        })
package com.trinhthanh.marketplace.cart;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
