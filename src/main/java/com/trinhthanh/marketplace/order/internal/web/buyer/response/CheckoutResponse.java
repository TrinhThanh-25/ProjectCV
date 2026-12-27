package com.trinhthanh.marketplace.order.internal.web.buyer.response;

import com.trinhthanh.marketplace.order.internal.service.CheckoutView;
import com.trinhthanh.marketplace.payment.api.PaymentLineStatus;
import com.trinhthanh.marketplace.payment.api.PaymentMethod;
import com.trinhthanh.marketplace.payment.api.PaymentSummary;
import com.trinhthanh.marketplace.shared.image.ImageResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.shared.money.Money;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A placed Checkout: its Orders, one per Shop, and its Payment. It carries no Shop owner's ID. */
public record CheckoutResponse(
        UUID id,
        Instant placedAt,
        @Nullable String platformVoucherCode,
        Money platformDiscountTotal,
        List<OrderResponse> orders,
        PaymentResponse payment) {

    public CheckoutResponse {
        orders = List.copyOf(orders);
    }

    public static CheckoutResponse from(CheckoutView view, ImageUrls imageUrls) {
        return new CheckoutResponse(
                view.id(),
                view.placedAt(),
                view.platformVoucherCode(),
                view.platformDiscountTotal(),
                view.orders().stream()
                        .map(order -> OrderResponse.from(order, imageUrls))
                        .toList(),
                PaymentResponse.from(view.payment()));
    }

    /** One Order with its totals, its copy of the Address and its items. */
    public record OrderResponse(
            UUID id,
            UUID shopId,
            String status,
            Money merchandiseTotal,
            Money shippingFee,
            Money shopDiscount,
            Money platformDiscount,
            @Nullable String shopVoucherCode,
            Money payableTotal,
            Recipient recipient,
            Instant placedAt,
            List<ItemResponse> items) {

        public OrderResponse {
            items = List.copyOf(items);
        }

        static OrderResponse from(CheckoutView.OrderView order, ImageUrls imageUrls) {
            return new OrderResponse(
                    order.id(),
                    order.shopId(),
                    order.status(),
                    order.merchandiseTotal(),
                    order.shippingFee(),
                    order.shopDiscount(),
                    order.platformDiscount(),
                    order.shopVoucherCode(),
                    order.payableTotal(),
                    new Recipient(order.recipientName(), order.recipientPhone(), order.addressLine()),
                    order.placedAt(),
                    order.items().stream()
                            .map(item -> ItemResponse.from(item, imageUrls))
                            .toList());
        }
    }

    /** The Address as the Order copied it. Personal data: never logged. */
    public record Recipient(String name, String phone, String addressLine) {

        @Override
        public String toString() {
            return "Recipient[redacted]";
        }
    }

    /** One Order item as it was at checkout. */
    public record ItemResponse(
            UUID id,
            UUID variantId,
            UUID productId,
            String productName,
            List<String> optionValues,
            @Nullable ImageResponse image,
            Money unitPrice,
            int quantity,
            Money lineTotal) {

        public ItemResponse {
            optionValues = List.copyOf(optionValues);
        }

        static ItemResponse from(CheckoutView.ItemView item, ImageUrls imageUrls) {
            return new ItemResponse(
                    item.id(),
                    item.variantId(),
                    item.productId(),
                    item.productName(),
                    item.optionValues(),
                    imageUrls.ofNullable(item.imageId()),
                    item.unitPrice(),
                    item.quantity(),
                    item.lineTotal());
        }
    }

    /** The Checkout's Payment. {@code amount} is the sum of its lines. */
    public record PaymentResponse(UUID id, PaymentMethod method, Money amount, List<PaymentLineResponse> lines) {

        public PaymentResponse {
            lines = List.copyOf(lines);
        }

        static PaymentResponse from(PaymentSummary payment) {
            return new PaymentResponse(
                    payment.id(),
                    payment.method(),
                    payment.amount(),
                    payment.lines().stream()
                            .map(line -> new PaymentLineResponse(line.orderId(), line.amount(), line.status()))
                            .toList());
        }
    }

    /** One Order's share of the Payment. */
    public record PaymentLineResponse(UUID orderId, Money amount, PaymentLineStatus status) {}
}
