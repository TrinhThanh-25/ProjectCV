/**
 * Stock per Variant: the On-hand quantity a Seller sets, and the Reservations that hold it for Orders. Owns the tables
 * {@code stocks} and {@code reservations}. Serves no endpoint: other
 * modules call {@code inventory::api} inside their own transactions (ADR-0016). Depends on {@code shared} only. Publishes {@code inventory::event}.
 */
@NullMarked
@ApplicationModule(
        id = "inventory",
        displayName = "Inventory",
        allowedDependencies = {"shared"})
package com.trinhthanh.marketplace.inventory;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
