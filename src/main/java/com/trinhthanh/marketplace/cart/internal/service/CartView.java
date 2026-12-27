package com.trinhthanh.marketplace.cart.internal.service;

import com.trinhthanh.marketplace.cart.api.UnavailableReason;
import com.trinhthanh.marketplace.promotion.api.Quote.Applied;
import com.trinhthanh.marketplace.promotion.api.Quote.Offer;
import com.trinhthanh.marketplace.shared.money.Money;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * The Cart as built for a response: Shop groups, newest first, with totals over the selected, purchasable items.
 *
 * @param platformVoucher the applied Platform voucher
 * @param wallet each Voucher of the Buyer's wallet with its savings or reason
 * @param subtotal the merchandise less both discounts, before shipping
 */
public record CartView(
        List<ShopGroup> shops,
        int selectedCount,
        int selectedQuantity,
        Money merchandiseTotal,
        @Nullable Applied platformVoucher,
        List<Offer> wallet,
        Money shopDiscountTotal,
        Money platformDiscount,
        Money subtotal) {

    public CartView {
        shops = List.copyOf(shops);
        wallet = List.copyOf(wallet);
    }

    /**
     * One Shop's items. {@code subtotal} covers its selected, purchasable items.
     *
     * @param voucher the applied Shop voucher
     * @param vouchers the Shop's active vouchers with their savings or reason
     */
    public record ShopGroup(
            UUID shopId,
            String name,
            String slug,
            List<Item> items,
            Money subtotal,
            @Nullable Applied voucher,
            List<Offer> vouchers) {

        public ShopGroup {
            items = List.copyOf(items);
            vouchers = List.copyOf(vouchers);
        }
    }

    /** One Cart item with the current facts about its Variant. */
    public record Item(
            UUID itemId,
            UUID variantId,
            UUID productId,
            String productName,
            String productSlug,
            List<String> optionValues,
            @Nullable UUID imageId,
            Money unitPrice,
            Money lineTotal,
            int quantity,
            int availableQuantity,
            boolean selected,
            boolean purchasable,
            @Nullable UnavailableReason unavailableReason,
            Instant addedAt) {

        public Item {
            optionValues = List.copyOf(optionValues);
        }
    }
}
