package com.trinhthanh.marketplace.order.internal.service;

import com.trinhthanh.marketplace.order.internal.entity.Order;
import com.trinhthanh.marketplace.order.internal.entity.enums.CancelReason;
import com.trinhthanh.marketplace.order.internal.entity.enums.CancelledBy;
import com.trinhthanh.marketplace.order.internal.service.CheckoutView.ItemView;
import com.trinhthanh.marketplace.payment.api.OrderPayment;
import com.trinhthanh.marketplace.payment.api.PaymentLineStatus;
import com.trinhthanh.marketplace.payment.api.PaymentMethod;
import com.trinhthanh.marketplace.shared.money.Money;
import com.trinhthanh.marketplace.shop.api.ShopSummary;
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
        Money shopDiscount,
        Money platformDiscount,
        @Nullable String shopVoucherCode,
        @Nullable String platformVoucherCode,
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

    static OrderDetailView of(
            Order order, ShopSummary shop, OrderPayment payment, @Nullable String platformVoucherCode) {
        CancelledBy cancelledBy = order.getCancelledBy();
        CancelReason cancelReason = order.getCancelReason();
        return new OrderDetailView(
                order.getId(),
                order.getShopId(),
                shop.name(),
                shop.slug(),
                order.getStatus().name(),
                order.getMerchandiseTotal(),
                order.getShippingFee(),
                order.getShopDiscount(),
                order.getPlatformDiscount(),
                order.getShopVoucherCode(),
                platformVoucherCode,
                order.getPayableTotal(),
                order.getRecipientName(),
                order.getRecipientPhone(),
                order.getAddressLine(),
                order.getPlacedAt(),
                order.getConfirmedAt(),
                order.getShippedAt(),
                order.getCompletedAt(),
                order.getCancelledAt(),
                cancelledBy == null ? null : cancelledBy.name(),
                cancelReason == null ? null : cancelReason.name(),
                order.getCancelNote(),
                order.getCarrierName(),
                order.getTrackingNumber(),
                payment.method(),
                payment.lineStatus(),
                order.getItems().stream().map(ItemView::of).toList());
    }

    @Override
    public String toString() {
        return "OrderDetailView[" + id + ", recipient redacted]";
    }
}
