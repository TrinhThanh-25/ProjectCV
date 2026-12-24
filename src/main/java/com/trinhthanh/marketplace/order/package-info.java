/**
 * Checkout and Orders: a Checkout splits the Cart's selected items into one Order per Shop (ADR-0003), in one local
 * transaction (ADR-0007). Owns the tables {@code checkouts}, {@code orders} and {@code order_items}. Depends on
 * {@code shared}; on {@code cart::api} (the selected items, then their removal), {@code promotion::api} and {@code promotion::exception} (Redemption and the Platform discount split), {@code inventory::api} (Reservations),
 * {@code user::api} and {@code user::id} (the Address copy), {@code payment::api} (the Payment and its lines),
 * {@code identity::api}, {@code identity::id} and {@code identity::exception} (the caller and the Email verification
 * gate), {@code shop::api} and {@code shop::id} (the Shops an Order belongs to, ADR-0017) and {@code platform::api}
 * (idempotency and rate limits).
 */
@NullMarked
@ApplicationModule(
        id = "order",
        displayName = "Order",
        allowedDependencies = {
            "shared",
            "cart::api",
            "promotion::api",
            "promotion::exception",
            "inventory::api",
            "user::api",
            "user::id",
            "shop::api",
            "shop::id",
            "payment::api",
            "identity::api",
            "identity::id",
            "identity::exception",
            "platform::api"
        })
package com.trinhthanh.marketplace.order;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
