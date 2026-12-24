package com.trinhthanh.marketplace.cart.api;

import com.trinhthanh.marketplace.promotion.api.Quote.Applied;
import com.trinhthanh.marketplace.shared.money.Money;
import com.trinhthanh.marketplace.shop.id.ShopId;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * What checkout reads of the Cart: the selected items, and the vouchers applied with what the quote that
 * {@code GET /api/v1/me/cart} shows says of them, so the Order's amounts are the ones the Buyer saw.
 *
 * @param shopVouchers the applied Shop voucher of each Shop that has one, whether or not it has a selected item
 * @param platform the applied Platform voucher
 * @param platformDiscount the Platform discount of the applied voucher, 0 when none qualifies
 */
public record CheckoutCart(
        List<CheckoutItem> items,
        Map<ShopId, Applied> shopVouchers,
        @Nullable Applied platform,
        Money platformDiscount) {

    public CheckoutCart {
        items = List.copyOf(items);
        shopVouchers = Map.copyOf(shopVouchers);
    }
}
