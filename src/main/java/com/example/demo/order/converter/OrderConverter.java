package com.example.demo.order.converter;

import com.example.demo.order.dto.response.OrderResponse;
import com.example.demo.order.dto.response.OrderSummaryResponse;
import com.example.demo.order.entity.Order;
import com.example.demo.payment.dto.response.PaymentResponse;
import com.example.demo.shipping.dto.response.ShipmentResponse;
import com.example.demo.shop.converter.ShopConverter;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class OrderConverter {

    private final OrderItemConverter orderItemConverter;
    private final ShopConverter shopConverter;

    public OrderConverter() {
        this(new OrderItemConverter(), new ShopConverter());
    }

    @Autowired
    public OrderConverter(OrderItemConverter orderItemConverter, ShopConverter shopConverter) {
        this.orderItemConverter = orderItemConverter;
        this.shopConverter = shopConverter;
    }

    public OrderResponse toResponse(
        Order order,
        List<ShipmentResponse> shipments,
        PaymentResponse payment
    ) {
        return OrderResponse.builder()
            .id(order.getId())
            .orderNumber(order.getOrderNumber())
            .placedAt(order.getPlacedAt())
            .orderStatus(order.getOrderStatus())
            .merchandiseTotal(order.getMerchandiseTotal())
            .discountTotal(order.getDiscountTotal())
            .shippingFee(order.getShippingFee())
            .payableTotal(order.getPayableTotal())
            .recipientNameSnapshot(order.getRecipientNameSnapshot())
            .recipientPhoneSnapshot(order.getRecipientPhoneSnapshot())
            .deliveryAddressSnapshot(order.getDeliveryAddressSnapshot())
            .checkoutId(order.getCheckout() == null ? null : order.getCheckout().getId())
            .shopId(order.getShop() == null ? null : order.getShop().getId())
            .items(
                order.getOrderItems() == null
                    ? List.of()
                    : orderItemConverter.toResponseList(order.getOrderItems())
            )
            .shipments(shipments)
            .payment(payment)
            .build();
    }

    public OrderSummaryResponse toSummaryResponse(Order order) {
        return OrderSummaryResponse.builder()
            .id(order.getId())
            .orderNumber(order.getOrderNumber())
            .items(
                order.getOrderItems() == null
                    ? List.of()
                    : orderItemConverter.toResponseList(order.getOrderItems())
            )
            .orderStatus(order.getOrderStatus())
            .shop(
                order.getShop() == null
                    ? null
                    : shopConverter.toSummaryResponse(order.getShop(), null, null, null, null)
            )
            .payableTotal(order.getPayableTotal())
            .build();
    }

    public List<OrderSummaryResponse> toSummaryResponseList(List<Order> orders) {
        return orders.stream().map(this::toSummaryResponse).toList();
    }
}
