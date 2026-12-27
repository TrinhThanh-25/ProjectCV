/**
 * Seller Shops: the Shop, its slug and the Seller's own endpoints. Owns the table {@code shops}. Depends on
 * {@code shared}, on {@code media::api} (to check a logo or banner Image) and on {@code identity::api} and
 * {@code identity::id} (the caller and the owner's {@code UserId}), and on {@code platform::api} (the idempotency key).
 */
@NullMarked
@ApplicationModule(
        id = "shop",
        displayName = "Shop",
        allowedDependencies = {"shared", "media::api", "identity::api", "identity::id", "platform::api"})
package com.trinhthanh.marketplace.shop;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
