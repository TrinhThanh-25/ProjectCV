package com.trinhthanh.marketplace.inventory.api;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * What other modules may ask of {@code inventory} synchronously. It takes plain Variant IDs, since {@code inventory}
 * cannot see {@code catalog}'s types. Every write joins the caller's transaction and fails without one.
 */
public interface InventoryApi {

    /** Starts a Variant's Stock with {@code onHand} available and nothing reserved. */
    void create(UUID variantId, int onHand);

    /**
     * Sets the On-hand quantity: {@code available} becomes {@code onHand - reserved}, in one conditional UPDATE.
     *
     * @throws com.trinhthanh.marketplace.shared.error.DomainException with {@code INVENTORY_ON_HAND_BELOW_RESERVED}
     *     if {@code onHand} is below what Reservations hold
     */
    void setOnHand(UUID variantId, int onHand);

    /** The On-hand quantity ({@code available + reserved}) of each Variant that has Stock, in one query. */
    Map<UUID, Integer> onHand(Collection<UUID> variantIds);

    /**
     * The available quantity ({@code on hand - reserved}) of each Variant that has Stock, in one query. A Variant with
     * no Stock row is absent: read it as 0.
     */
    Map<UUID, Integer> available(Collection<UUID> variantIds);

    /** Removes the Stock of a deleted Variant. */
    void delete(UUID variantId);
}
