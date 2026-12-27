package com.trinhthanh.marketplace.order.internal.web.buyer.response;

import com.trinhthanh.marketplace.order.internal.service.OrderDetailView;
import com.trinhthanh.marketplace.order.internal.web.buyer.response.CheckoutResponse.ItemResponse;
import com.trinhthanh.marketplace.order.internal.web.buyer.response.CheckoutResponse.Recipient;
import com.trinhthanh.marketplace.payment.api.PaymentLineStatus;
import com.trinhthanh.marketplace.payment.api.PaymentMethod;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.shared.money.Money;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * One Order as its Buyer sees it. Each step time is null until the step happens, and the Cancellation and Shipping
 * fields until the Order is cancelled or shipped. It carries no Shop owner's ID.
 */
public record OrderDetailResponse(
        UUID id,
        OrderShopResponse shop,
        String status,
        Money merchandiseTotal,
        Money shippingFee,
        Money shopDiscount,
        Money platformDiscount,
        @Nullable String shopVoucherCode,
        @Nullable String platformVoucherCode,
        Money payableTotal,
        Recipient recipient,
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
        Payment payment,
        List<ItemResponse> items) {

    public OrderDetailResponse {
        items = List.copyOf(items);
    }

    public static OrderDetailResponse from(OrderDetailView view, ImageUrls imageUrls) {
        return new OrderDetailResponse(
                view.id(),
                new OrderShopResponse(view.shopId(), view.shopName(), view.shopSlug()),
                view.status(),
                view.merchandiseTotal(),
                view.shippingFee(),
                view.shopDiscount(),
                view.platformDiscount(),
                view.shopVoucherCode(),
                view.platformVoucherCode(),
                view.payableTotal(),
                new Recipient(view.recipientName(), view.recipientPhone(), view.addressLine()),
                view.placedAt(),
                view.confirmedAt(),
                view.shippedAt(),
                view.completedAt(),
                view.cancelledAt(),
                view.cancelledBy(),
                view.cancelReason(),
                view.cancelNote(),
                view.carrierName(),
                view.trackingNumber(),
                new Payment(view.paymentMethod(), view.paymentStatus()),
                view.items().stream()
                        .map(item -> ItemResponse.from(item, imageUrls))
                        .toList());
    }

    /** How the Order is paid and where its Payment line stands. */
    public record Payment(PaymentMethod method, PaymentLineStatus status) {}

    @Override
    public String toString() {
        return "OrderDetailResponse[" + id + ", recipient redacted]";
    }
}
