package com.trinhthanh.marketplace.order.internal.web.buyer.response;

import java.util.UUID;

/** The Shop an Order belongs to, as the Buyer sees it: never its owner. */
public record OrderShopResponse(UUID id, String name, String slug) {}
