package com.trinhthanh.marketplace.order.internal.service;

import com.trinhthanh.marketplace.order.internal.service.CheckoutView.ItemView;
import com.trinhthanh.marketplace.payment.api.PaymentLineStatus;
import com.trinhthanh.marketplace.payment.api.PaymentMethod;
import com.trinhthanh.marketplace.shared.money.Money;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * One Order as its Buyer sees it: items, totals, the Address copy, the time of each step, the Payment line, the
 * Shipping details and the Cancellation. It carries no Shop owner's ID.
 */
public record OrderDetailView(
        UUID id,
        UUID shopId,
        String shopName,
        String shopSlug,
        String status,
        Money merchandiseTotal,
        Money shippingFee,
        Money payableTotal,
        String recipientName,
        String recipientPhone,
        String addressLine,
        Instant placedAt,
        @Nullable Instant confirmedAt,
        @Nullable Instant shippedAt,
        @Nullable Instant completedAt,
        @Nullable Instant cancelledAt,
        @Nullable String cancelledBy,
        @Nullable String cancelReason,
        @Nullable String cancelNote,
        @Nullable String carrierName,
        @Nullable String trackingNumber,
        PaymentMethod paymentMethod,
        PaymentLineStatus paymentStatus,
        List<ItemView> items) {

    public OrderDetailView {
        items = List.copyOf(items);
    }

    @Override
    public String toString() {
        return "OrderDetailView[" + id + ", recipient redacted]";
    }
}
