package com.example.demo.order.converter;

import com.example.demo.order.dto.request.OrderRequest;
import com.example.demo.order.dto.response.OrderResponse;
import com.example.demo.order.entity.Order;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class OrderConverter {

    public Order toEntity(OrderRequest orderRequest) {
        Order order = new Order();
        order.setOrderNumber(orderRequest.getOrderNumber());
        order.setPlacedAt(orderRequest.getPlacedAt());
        order.setOrderStatus(orderRequest.getOrderStatus());
        order.setMerchandiseTotal(orderRequest.getMerchandiseTotal());
        order.setDiscountTotal(orderRequest.getDiscountTotal());
        order.setShippingFee(orderRequest.getShippingFee());
        order.setPayableTotal(orderRequest.getPayableTotal());
        order.setRecipientNameSnapshot(orderRequest.getRecipientNameSnapshot());
        order.setRecipientPhoneSnapshot(orderRequest.getRecipientPhoneSnapshot());
        order.setDeliveryAddressSnapshot(orderRequest.getDeliveryAddressSnapshot());
        return order;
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
        return orderResponse;
    }

    public List<OrderResponse> toResponseList(List<Order> orders) {
        return orders.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            OrderRequest orderRequest,
            Order order
    ) {
        order.setOrderNumber(orderRequest.getOrderNumber());
        order.setPlacedAt(orderRequest.getPlacedAt());
        order.setOrderStatus(orderRequest.getOrderStatus());
        order.setMerchandiseTotal(orderRequest.getMerchandiseTotal());
        order.setDiscountTotal(orderRequest.getDiscountTotal());
        order.setShippingFee(orderRequest.getShippingFee());
        order.setPayableTotal(orderRequest.getPayableTotal());
        order.setRecipientNameSnapshot(orderRequest.getRecipientNameSnapshot());
        order.setRecipientPhoneSnapshot(orderRequest.getRecipientPhoneSnapshot());
        order.setDeliveryAddressSnapshot(orderRequest.getDeliveryAddressSnapshot());
    }
}
