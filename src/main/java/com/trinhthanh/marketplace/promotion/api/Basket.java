package com.trinhthanh.marketplace.promotion.api;

import com.trinhthanh.marketplace.shared.money.Money;
import com.trinhthanh.marketplace.shop.id.ShopId;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * The selected part of a Cart and the vouchers applied to it.
 *
 * @param platformVoucherId the applied Platform voucher
 */
public record Basket(List<ShopBasket> shops, @Nullable UUID platformVoucherId) {

    public Basket {
        shops = List.copyOf(shops);
    }

    /**
     * One Shop's selected merchandise, zero when none of its items is selected, and its applied Voucher.
     */
    public record ShopBasket(
            ShopId shopId, Money merchandise, @Nullable UUID voucherId) {}
}
