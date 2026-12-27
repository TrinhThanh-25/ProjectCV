package com.trinhthanh.marketplace.order.internal.service;

import com.trinhthanh.marketplace.order.internal.entity.Checkout;
import com.trinhthanh.marketplace.order.internal.entity.Order;
import com.trinhthanh.marketplace.order.internal.entity.OrderItem;
import com.trinhthanh.marketplace.payment.api.PaymentSummary;
import com.trinhthanh.marketplace.shared.money.Money;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A placed Checkout with its Orders and its Payment. */
public record CheckoutView(
        UUID id,
        Instant placedAt,
        @Nullable String platformVoucherCode,
        Money platformDiscountTotal,
        List<OrderView> orders,
        PaymentSummary payment) {

    public CheckoutView {
        orders = List.copyOf(orders);
    }

    static CheckoutView of(Checkout checkout, List<Order> orders, PaymentSummary payment) {
        return new CheckoutView(
                checkout.getId(),
                checkout.getPlacedAt(),
                checkout.getPlatformVoucherCode(),
                checkout.getPlatformDiscountTotal(),
                orders.stream().map(OrderView::of).toList(),
                payment);
    }

    /** One Order with its totals, its Address copy and its items. */
    public record OrderView(
            UUID id,
            UUID shopId,
            String status,
            Money merchandiseTotal,
            Money shippingFee,
            Money shopDiscount,
            Money platformDiscount,
            @Nullable String shopVoucherCode,
            Money payableTotal,
            String recipientName,
            String recipientPhone,
            String addressLine,
            Instant placedAt,
            List<ItemView> items) {

        public OrderView {
            items = List.copyOf(items);
        }

        static OrderView of(Order order) {
            return new OrderView(
                    order.getId(),
                    order.getShopId(),
                    order.getStatus().name(),
                    order.getMerchandiseTotal(),
                    order.getShippingFee(),
                    order.getShopDiscount(),
                    order.getPlatformDiscount(),
                    order.getShopVoucherCode(),
                    order.getPayableTotal(),
                    order.getRecipientName(),
                    order.getRecipientPhone(),
                    order.getAddressLine(),
                    order.getPlacedAt(),
                    order.getItems().stream().map(ItemView::of).toList());
        }

        @Override
        public String toString() {
            return "OrderView[" + id + ", recipient redacted]";
        }
    }

    /** One Order item as copied at checkout. */
    public record ItemView(
            UUID id,
            UUID variantId,
            UUID productId,
            String productName,
            List<String> optionValues,
            @Nullable UUID imageId,
            Money unitPrice,
            int quantity,
            Money lineTotal) {

        public ItemView {
            optionValues = List.copyOf(optionValues);
        }

        static ItemView of(OrderItem item) {
            return new ItemView(
                    item.getId(),
                    item.getVariantId(),
                    item.getProductId(),
                    item.getProductName(),
                    item.getOptionValues(),
                    item.getImageId(),
                    item.getUnitPrice(),
                    item.getQuantity(),
                    item.getLineTotal());
        }
    }
}
