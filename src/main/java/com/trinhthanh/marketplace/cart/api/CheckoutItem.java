package com.trinhthanh.marketplace.cart.api;

import com.trinhthanh.marketplace.shared.money.Money;
import com.trinhthanh.marketplace.shop.id.ShopId;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A selected Cart item as checkout reads it.
 *
 * @param cartItemId null on buy now, which has no Cart item
 * @param unitPrice the Variant's current price
 * @param unavailableReason null while the item can be bought
 */
public record CheckoutItem(
        @Nullable UUID cartItemId,
        UUID variantId,
        UUID productId,
        ShopId shopId,
        String productName,
        List<String> optionValues,
        @Nullable UUID imageId,
        Money unitPrice,
        int quantity,
        @Nullable UnavailableReason unavailableReason) {

    public CheckoutItem {
        optionValues = List.copyOf(optionValues);
    }
}
