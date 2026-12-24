package com.trinhthanh.marketplace.payment.api;

import com.trinhthanh.marketplace.shared.money.Money;
import java.util.List;
import java.util.UUID;

/** A Payment and its lines. {@code amount} is the sum of the lines. */
public record PaymentSummary(UUID id, PaymentMethod method, Money amount, List<Line> lines) {

    public PaymentSummary {
        lines = List.copyOf(lines);
    }

    /** One Order's line. */
    public record Line(UUID orderId, Money amount, PaymentLineStatus status) {}
}
