package com.example.demo.order.service;

import com.example.demo.cart.entity.CartItem;
import com.example.demo.order.entity.Order;
import com.example.demo.order.entity.OrderItem;
import java.util.List;
import java.util.Map;

public interface OrderItemService {
    Map<Long, Long> getSoldQuantitiesForProducts(List<Long> productIds);

    OrderItem createOrderItem(Order order, CartItem cartItem);

    List<OrderItem> saveOrderItems(List<OrderItem> orderItems);

    OrderItem getOrderItemEntity(Long userId, Long orderId, Long orderItemId);

    long getSoldQuantityForProduct(Long productId);

    void validateReviewableOrderItem(OrderItem orderItem);
}
