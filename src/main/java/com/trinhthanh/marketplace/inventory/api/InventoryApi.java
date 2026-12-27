package com.trinhthanh.marketplace.inventory.api;

import java.util.Collection;
import java.util.List;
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

    /**
     * Holds the lines' quantities: each moves from available to reserved and is recorded as an {@code ACTIVE}
     * Reservation of its Order. Called once per Checkout with every Order's lines: the Stock rows are locked in
     * ascending Variant ID across all of them, so two checkouts never lock the same rows in opposite orders.
     *
     * @throws com.trinhthanh.marketplace.shared.error.DomainException with {@code INVENTORY_INSUFFICIENT_STOCK} if a
     *     Variant has less available than its line asks for; the caller's whole transaction then rolls back
     */
    void reserve(List<ReservationLine> lines);

    /**
     * Takes the Order's {@code ACTIVE} Reservations out of Stock for good (Shipping): each becomes {@code COMMITTED}
     * and {@code reserved} drops by its quantity, so On-hand drops and available stays. Only {@code ACTIVE} rows
     * count, so a repeat changes nothing. Publishes a {@code StockChangedEvent} per Variant it changes.
     */
    void commit(UUID orderId);

    /**
     * Gives the Order's {@code ACTIVE} Reservations back (Cancellation): each becomes {@code RELEASED} and its quantity
     * moves from {@code reserved} to available. Only {@code ACTIVE} rows count, so a repeat changes nothing. Publishes
     * a {@code StockChangedEvent} per Variant it changes.
     */
    void release(UUID orderId);

    /** Removes the Stock of a deleted Variant. */
    void delete(UUID variantId);
}
