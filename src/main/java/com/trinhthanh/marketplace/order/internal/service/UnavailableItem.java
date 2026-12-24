package com.trinhthanh.marketplace.order.internal.service;

import com.trinhthanh.marketplace.cart.api.UnavailableReason;
import java.util.UUID;

/** One entry of {@code ORDER_ITEMS_UNAVAILABLE}'s {@code items[]}: a selected Cart item and why it cannot be bought. */
public record UnavailableItem(UUID cartItemId, UnavailableReason reason) {}
