package com.example.demo.order.service;

import com.example.demo.cart.entity.CartItem;
import com.example.demo.order.entity.Order;
import com.example.demo.order.entity.OrderItem;
import java.util.List;

public interface OrderItemService {
    OrderItem createOrderItem(Order order, CartItem cartItem);

    List<OrderItem> saveOrderItems(List<OrderItem> orderItems);

    OrderItem getOrderItemEntity(Long userId, Long orderId, Long orderItemId);

    long getSoldQuantityForProduct(Long productId);

    void validateReviewableOrderItem(OrderItem orderItem);
}
