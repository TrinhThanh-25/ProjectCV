package com.trinhthanh.marketplace.cart.api;

import com.trinhthanh.marketplace.promotion.api.Quote.Offer;
import com.trinhthanh.marketplace.shop.api.ShopSummary;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * A buy now as checkout reads it.
 *
 * @param cart the one item (none when the Variant is unknown) and the vouchers given, as a Cart checkout would read them
 * @param ownShop whether the Buyer owns the Variant's Shop
 * @param availableQuantity the Variant's available Stock
 * @param shop the Variant's Shop, null when the Variant is unknown
 * @param productSlug the Variant's Product's Slug, null when the Variant is unknown
 * @param shopOffers the Shop's active vouchers; empty when the Variant is refused before any voucher work
 * @param wallet the Buyer's wallet; empty when the Variant is refused before any voucher work
 */
public record BuyNowBasket(
        CheckoutCart cart,
        boolean ownShop,
        int availableQuantity,
        @Nullable ShopSummary shop,
        @Nullable String productSlug,
        List<Offer> shopOffers,
        List<Offer> wallet) {

    public BuyNowBasket {
        shopOffers = List.copyOf(shopOffers);
        wallet = List.copyOf(wallet);
    }
}
