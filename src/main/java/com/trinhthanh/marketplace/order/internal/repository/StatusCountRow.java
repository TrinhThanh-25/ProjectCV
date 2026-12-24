package com.trinhthanh.marketplace.order.internal.repository;

import com.trinhthanh.marketplace.order.internal.entity.enums.OrderStatus;

/** How many of a caller's Orders have one status. */
public record StatusCountRow(OrderStatus status, long count) {}
