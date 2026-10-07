package com.example.demo.order.service;

import java.util.List;

import com.example.demo.order.dto.response.OrderResponse;
import com.example.demo.order.dto.response.OrderSummaryResponse;
import com.example.demo.order.entity.Order;
import com.example.demo.order.entity.OrderItem;

public interface OrderService {
    List<OrderSummaryResponse> getOrdersForUser(Long userId);

    OrderResponse getOrder(Long userId, Long orderId);

    Order getRequiredOrderForUser(Long userId, Long orderId);

    OrderItem getReviewableOrderItem(Long userId, Long orderId, Long orderItemId);

    long getSoldQuantityForProduct(Long productId);

    void payForOrder(Long userId, Long orderId);
}
