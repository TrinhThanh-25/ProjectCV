package com.trinhthanh.marketplace.promotion.api;

import com.trinhthanh.marketplace.shared.money.Money;
import com.trinhthanh.marketplace.shop.id.ShopId;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * What the vouchers would save on a {@link Basket}.
 *
 * @param shops one entry per Shop of the basket, in its order
 * @param platform the applied Platform voucher
 * @param wallet each Voucher of the Buyer's wallet
 * @param shopDiscountTotal the shop discounts of the applied vouchers that qualify
 * @param platformDiscount the Platform discount, on what remains after the shop discounts; 0 when none qualifies
 */
public record Quote(
        List<ShopQuote> shops,
        @Nullable Applied platform,
        List<Offer> wallet,
        Money shopDiscountTotal,
        Money platformDiscount) {

    public Quote {
        shops = List.copyOf(shops);
        wallet = List.copyOf(wallet);
    }

    /**
     * One Shop of the basket.
     *
     * @param offers the Shop's active vouchers
     * @param platformShare this Shop's share of the Platform discount
     */
    public record ShopQuote(ShopId shopId, @Nullable Applied applied, List<Offer> offers, Money platformShare) {

        public ShopQuote {
            offers = List.copyOf(offers);
        }
    }

    /**
     * An applied Voucher. It stays applied when it stops qualifying.
     *
     * @param reason null while it qualifies; else a {@code PROMOTION_*} code or {@code NO_SELECTED_ITEMS}
     * @param savings 0 when it does not qualify
     */
    public record Applied(
            UUID voucherId,
            String code,
            String title,
            boolean applicable,
            @Nullable String reason,
            Money savings) {}

    /**
     * A Voucher the Buyer could apply.
     *
     * @param reason null while it qualifies; else a {@code PROMOTION_*} code or {@code NO_SELECTED_ITEMS}
     * @param savings 0 when it does not qualify
     */
    public record Offer(
            UUID voucherId,
            String code,
            String title,
            @Nullable String reason,
            Money savings) {}
}
