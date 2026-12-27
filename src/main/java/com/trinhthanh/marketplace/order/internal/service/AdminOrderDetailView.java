package com.trinhthanh.marketplace.order.internal.service;

import java.util.UUID;

/** An Order's detail with the Buyer's User ID, which only an Admin reads. */
public record AdminOrderDetailView(UUID buyerId, OrderDetailView order) {}
