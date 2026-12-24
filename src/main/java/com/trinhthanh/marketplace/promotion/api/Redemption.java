package com.trinhthanh.marketplace.promotion.api;

import com.trinhthanh.marketplace.shared.money.Money;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * One Voucher a Checkout uses.
 *
 * @param orderId the Order a Shop voucher was applied to; null for the Platform voucher, which belongs to the Checkout
 * @param discount what the Voucher takes off: the Order's shop discount, or the whole Platform discount
 */
public record Redemption(UUID voucherId, @Nullable UUID orderId, Money discount) {}
