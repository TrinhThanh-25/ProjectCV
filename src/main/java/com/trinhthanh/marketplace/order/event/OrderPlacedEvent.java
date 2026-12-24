package com.trinhthanh.marketplace.order.event;

import com.trinhthanh.marketplace.shared.money.Money;
import java.util.UUID;

/** An Order reached its Seller (at checkout for COD). Published once per Order, by the transaction that placed it. */
public record OrderPlacedEvent(
        UUID orderId, UUID checkoutId, UUID buyerId, UUID shopId, UUID shopOwnerId, String shopName, Money payable) {}
