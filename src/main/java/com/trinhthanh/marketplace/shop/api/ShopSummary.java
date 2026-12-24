package com.trinhthanh.marketplace.shop.api;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.shop.id.ShopId;

/**
 * A Shop as {@code cart} needs it: its owner (for the own-Product check, and for {@code order}, whose events carry the
 * owner to the Seller's order emails), name, Slug and whether it is active.
 */
public record ShopSummary(ShopId id, UserId owner, String name, String slug, boolean active) {}
