package com.trinhthanh.marketplace.order.internal.service;

import com.trinhthanh.marketplace.cart.api.UnavailableReason;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * One entry of {@code ORDER_ITEMS_UNAVAILABLE}'s {@code items[]}: a selected Cart item, or the buy-now Variant, and why
 * it cannot be bought.
 *
 * @param cartItemId null on buy now
 */
public record UnavailableItem(@Nullable UUID cartItemId, UUID variantId, UnavailableReason reason) {}
