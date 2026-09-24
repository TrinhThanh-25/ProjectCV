package com.example.demo.order.service;

import java.util.List;

import com.example.demo.order.dto.request.OrderRequest;
import com.example.demo.order.dto.response.OrderItemResponse;
import com.example.demo.order.dto.response.OrderResponse;

public interface OrderService {
    OrderResponse createOrder(Long userId, OrderRequest orderRequest);

    List<OrderResponse> getOrders(Long userId);

    OrderResponse getOrderById(Long userId, Long orderId);

    OrderResponse cancelOrder(Long userId, Long orderId);

    List<OrderItemResponse> getOrderItems(Long userId, Long orderId);
}
