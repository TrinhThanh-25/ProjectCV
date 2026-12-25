package com.trinhthanh.marketplace.order.internal.service;

import com.trinhthanh.marketplace.cart.api.BuyNowBasket;
import com.trinhthanh.marketplace.shared.money.Money;

/**
 * What a buy now would cost. Every amount is 0 when the item cannot be bought, as the Cart's totals count only
 * purchasable items.
 *
 * @param shippingFee the fee the Order would carry, 0 when the item cannot be bought
 */
public record BuyNowQuote(
        BuyNowBasket basket,
        boolean purchasable,
        Money merchandiseTotal,
        Money shopDiscount,
        Money platformDiscount,
        Money shippingFee,
        Money payableTotal) {}
