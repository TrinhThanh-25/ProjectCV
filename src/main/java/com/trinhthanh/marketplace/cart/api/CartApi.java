package com.trinhthanh.marketplace.cart.api;

import com.trinhthanh.marketplace.identity.id.UserId;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * What checkout may ask of the Cart. Both methods join the caller's transaction and fail without one, so the Cart
 * changes commit with the Orders or not at all (transactions.md).
 */
public interface CartApi {

    /**
     * Locks the User's row, as every Cart write does, and returns the selected items with what an Order item copies and
     * why each cannot be bought, decided by the same code that answers {@code GET /api/v1/me/cart}. Empty when nothing
     * is selected.
     */
    List<CheckoutItem> selectedForCheckout(UserId user);

    /** Removes these items of the User's Cart. An ID that is not one of theirs is ignored. */
    void remove(UserId user, Collection<UUID> cartItemIds);
}
