package com.trinhthanh.marketplace.cart.api;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.shop.id.ShopId;
import java.util.Collection;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * What checkout may ask of the Cart. Both methods join the caller's transaction and fail without one, so the Cart
 * changes commit with the Orders or not at all (transactions.md).
 */
public interface CartApi {

    /**
     * Locks the User's row, as every Cart write does, and returns the selected items with what an Order item copies and
     * why each cannot be bought, decided by the same code that answers {@code GET /api/v1/me/cart}. Empty when nothing
     * is selected, and the applied vouchers with their quote.
     */
    CheckoutCart selectedForCheckout(UserId user);

    /**
     * The one Variant of a buy now as checkout reads it, with the reason it cannot be bought, decided by the same code
     * as {@link #selectedForCheckout}, and the two vouchers' quote. Locks and writes nothing. It stops before any voucher
     * work when the Buyer owns the Shop or the Variant is not visible (unknown, {@code PRODUCT_UNAVAILABLE} or
     * {@code SHOP_UNAVAILABLE}); otherwise it checks each voucher's scope first.
     *
     * @throws com.trinhthanh.marketplace.shared.error.ResourceNotFoundException with {@code PROMOTION_VOUCHER_NOT_FOUND}
     *     for a voucher ID that is unknown or not of its scope
     */
    BuyNowBasket buyNow(
            UserId buyer, UUID variantId, int quantity, @Nullable UUID shopVoucherId, @Nullable UUID platformVoucherId);

    /**
     * Removes these items of the User's Cart, and clears the Platform voucher and the vouchers of the Shops they
     * belonged to: a voucher checked out leaves the Cart, and a Shop that was not checked out keeps its own. An ID that
     * is not one of the User's is ignored.
     */
    void remove(UserId user, Collection<UUID> cartItemIds, Collection<ShopId> checkedOutShops);
}
