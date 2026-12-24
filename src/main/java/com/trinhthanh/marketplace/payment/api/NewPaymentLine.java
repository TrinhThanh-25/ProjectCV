package com.trinhthanh.marketplace.payment.api;

import com.trinhthanh.marketplace.shared.money.Money;
import java.util.UUID;

/** One Order's share of a new Payment: its payable amount. */
public record NewPaymentLine(UUID orderId, Money amount) {}
