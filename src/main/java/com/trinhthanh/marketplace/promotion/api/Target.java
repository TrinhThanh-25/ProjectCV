package com.trinhthanh.marketplace.promotion.api;

import com.trinhthanh.marketplace.shared.money.Money;
import com.trinhthanh.marketplace.shop.id.ShopId;
import org.jspecify.annotations.Nullable;

/**
 * What a Voucher is applied to.
 *
 * @param shopId the Shop, or null for the Platform voucher
 * @param base the Shop's selected merchandise, or for the Platform voucher the selected merchandise of every Shop
 *     less their shop discounts
 */
public record Target(@Nullable ShopId shopId, Money base) {}
