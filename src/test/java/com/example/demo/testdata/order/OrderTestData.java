package com.example.demo.testdata.order;

import static com.example.demo.testdata.catalog.ProductTestData.inStockVariant;
import static com.example.demo.testdata.common.MoneyTestData.money;
import static com.example.demo.testdata.common.TimeTestData.EVENT_TIME;
import static com.example.demo.testdata.shop.ShopTestData.activeShop;
import static com.example.demo.testdata.shop.ShopTestData.shop;
import static com.example.demo.testdata.user.UserTestData.activeUser;
import static com.example.demo.testdata.user.UserTestData.user;

import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.order.entity.Checkout;
import com.example.demo.order.entity.Order;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.order.enums.CheckoutStatus;
import com.example.demo.order.enums.OrderStatus;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public final class OrderTestData {

    private OrderTestData() {}

    public static Checkout checkout() {
        return Checkout.builder().id(5L).user(user()).build();
    }

    public static Order order() {
        return Order.builder()
            .id(6L)
            .checkout(checkout())
            .shop(shop())
            .orderStatus(OrderStatus.PENDING)
            .merchandiseTotal(money("100.00"))
            .discountTotal(money("10.00"))
            .shippingFee(money("5.00"))
            .payableTotal(money("95.00"))
            .build();
    }

    public static Order pendingOrder() {
        Order order = order();
        order.setOrderNumber("ORDER-6");
        order.setPlacedAt(EVENT_TIME);
        order.setShop(activeShop());
        order.setRecipientNameSnapshot("Alice");
        order.setRecipientPhoneSnapshot("0901234567");
        order.setDeliveryAddressSnapshot("123 Main Street");
        order.setPayments(new ArrayList<>());
        order.setShipments(new ArrayList<>());

        Checkout checkout = order.getCheckout();
        checkout.setUser(activeUser());
        checkout.setPlacedAt(EVENT_TIME);
        checkout.setPayableTotal(order.getPayableTotal());
        checkout.setOrders(new ArrayList<>(List.of(order)));

        ProductVariant variant = inStockVariant();
        variant.getProduct().setShop(order.getShop());
        OrderItem item = OrderItem.builder()
            .id(10L)
            .order(order)
            .productVariant(variant)
            .productNameSnapshot("Demo product")
            .variantOptionsSnapshot("Blue / M")
            .imageUrlSnapshot("https://example.com/item.png")
            .unitPriceSnapshot(money("100.00"))
            .quantity(1)
            .lineTotal(money("100.00"))
            .build();
        order.setOrderItems(new ArrayList<>(List.of(item)));
        return order;
    }

    public static Order deliveredOrder() {
        Order order = pendingOrder();
        order.setOrderStatus(OrderStatus.DELIVERED);
        return order;
    }

    public static Order pendingOrder(int quantity) {
        Order order = pendingOrder();
        OrderItem item = order.getOrderItems().getFirst();
        item.setQuantity(quantity);
        item.setLineTotal(item.getUnitPriceSnapshot().multiply(BigDecimal.valueOf(quantity)));
        order.setMerchandiseTotal(item.getLineTotal());
        order.setPayableTotal(
            order
                .getMerchandiseTotal()
                .subtract(order.getDiscountTotal())
                .add(order.getShippingFee())
        );
        order.getCheckout().setPayableTotal(order.getPayableTotal());
        return order;
    }

    public static Order completedOrder() {
        Order order = pendingOrder();
        order.setOrderStatus(OrderStatus.COMPLETED);
        return order;
    }

    public static Order unsavedOrder() {
        Order order = pendingOrder();
        order.setId(null);
        order.getOrderItems().forEach(item -> item.setId(null));
        return order;
    }

    public static Checkout pendingCheckout() {
        return pendingOrder().getCheckout();
    }

    public static Checkout completedCheckout() {
        Checkout checkout = pendingCheckout();
        checkout.setCheckoutStatus(CheckoutStatus.COMPLETED);
        return checkout;
    }

    public static Checkout expiredCheckout() {
        Checkout checkout = pendingCheckout();
        checkout.setCheckoutStatus(CheckoutStatus.EXPIRED);
        return checkout;
    }

    public static OrderItem orderItem() {
        return pendingOrder().getOrderItems().getFirst();
    }

    public static OrderItem reviewableOrderItem() {
        return deliveredOrder().getOrderItems().getFirst();
    }
}
