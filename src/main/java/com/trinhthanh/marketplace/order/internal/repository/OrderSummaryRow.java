package com.trinhthanh.marketplace.order.internal.repository;

import com.trinhthanh.marketplace.order.internal.entity.enums.OrderStatus;
import com.trinhthanh.marketplace.shared.money.MoneyColumns;
import java.time.Instant;
import java.util.UUID;

/** One row of an Order list: what a summary shows of the Order itself. */
public record OrderSummaryRow(UUID id, UUID shopId, OrderStatus status, Instant placedAt, MoneyColumns payableTotal) {}
