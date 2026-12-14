package com.trinhthanh.marketplace.shop.api;

import com.trinhthanh.marketplace.shop.id.ShopId;

/** A Seller's Shop as other modules need it: its ID and whether it is {@code ACTIVE}. */
public record SellerShop(ShopId id, boolean active) {}
