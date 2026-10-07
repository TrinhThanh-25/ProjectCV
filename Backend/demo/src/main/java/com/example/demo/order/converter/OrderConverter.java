package com.example.demo.order.converter;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.example.demo.order.dto.response.OrderResponse;
import com.example.demo.order.dto.response.OrderSummaryResponse;
import com.example.demo.order.entity.Order;
import com.example.demo.shop.converter.ShopConverter;

@Component
public class OrderConverter {
    private final OrderItemConverter orderItemConverter;
    private final ShopConverter shopConverter;

    public OrderConverter() {
        this(new OrderItemConverter(), new ShopConverter());
    }

    @Autowired
    public OrderConverter(
            OrderItemConverter orderItemConverter,
            ShopConverter shopConverter) {
        this.orderItemConverter = orderItemConverter;
        this.shopConverter = shopConverter;
    }

    public OrderResponse toResponse(Order order) {
        OrderResponse orderResponse = new OrderResponse();
        orderResponse.setId(order.getId());
        orderResponse.setOrderNumber(order.getOrderNumber());
        orderResponse.setPlacedAt(order.getPlacedAt());
        orderResponse.setOrderStatus(order.getOrderStatus());
        orderResponse.setMerchandiseTotal(order.getMerchandiseTotal());
        orderResponse.setDiscountTotal(order.getDiscountTotal());
        orderResponse.setShippingFee(order.getShippingFee());
        orderResponse.setPayableTotal(order.getPayableTotal());
        orderResponse.setRecipientNameSnapshot(order.getRecipientNameSnapshot());
        orderResponse.setRecipientPhoneSnapshot(order.getRecipientPhoneSnapshot());
        orderResponse.setDeliveryAddressSnapshot(order.getDeliveryAddressSnapshot());
        orderResponse.setCheckoutId(order.getCheckout() == null ? null : order.getCheckout().getId());
        orderResponse.setShopId(order.getShop() == null ? null : order.getShop().getId());
        orderResponse.setItems(order.getOrderItems() == null
                ? List.of()
                : orderItemConverter.toResponseList(order.getOrderItems()));
        orderResponse.setCurrency(
                order.getCheckout() == null ? null : order.getCheckout().getCurrency()
        );
        return orderResponse;
    }

    public List<OrderResponse> toResponseList(List<Order> orders) {
        return orders.stream().map(this::toResponse).toList();
    }

    public OrderSummaryResponse toSummaryResponse(Order order) {
        OrderSummaryResponse response = new OrderSummaryResponse();
        response.setId(order.getId());
        response.setOrderNumber(order.getOrderNumber());
        response.setItems(order.getOrderItems() == null
                ? List.of()
                : orderItemConverter.toResponseList(order.getOrderItems()));
        response.setOrderStatus(order.getOrderStatus());
        response.setShop(order.getShop() == null
                ? null
                : shopConverter.toSummaryResponse(order.getShop(), null, null, null, null));
        response.setPayableTotal(order.getPayableTotal());
        return response;
    }

    public List<OrderSummaryResponse> toSummaryResponseList(List<Order> orders) {
        return orders.stream().map(this::toSummaryResponse).toList();
    }

}
