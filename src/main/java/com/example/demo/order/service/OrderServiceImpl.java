package com.example.demo.order.service;

import com.example.demo.order.converter.OrderConverter;
import com.example.demo.order.converter.OrderItemConverter;
import com.example.demo.order.dto.request.OrderRequest;
import com.example.demo.order.dto.response.OrderItemResponse;
import com.example.demo.order.dto.response.OrderResponse;
import com.example.demo.order.entity.Order;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.order.repository.OrderItemRepository;
import com.example.demo.order.repository.OrderRepository;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.user.entity.User;
import com.example.demo.user.repository.UserRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderServiceImpl implements OrderService {
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final UserRepository userRepository;
    private final OrderConverter orderConverter;
    private final OrderItemConverter orderItemConverter;

    public OrderServiceImpl(
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            UserRepository userRepository,
            OrderConverter orderConverter,
            OrderItemConverter orderItemConverter) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.userRepository = userRepository;
        this.orderConverter = orderConverter;
        this.orderItemConverter = orderItemConverter;
    }

    @Override
    @Transactional
    public OrderResponse createOrder(Long userId, OrderRequest orderRequest) {
        getUser(userId);
        Order order = orderConverter.toEntity(orderRequest);
        order = orderRepository.save(order);
        return orderConverter.toResponse(order);
    }

    @Override
    public List<OrderResponse> getOrders(Long userId) {
        getUser(userId);
        List<Order> orders = orderRepository.findByCheckoutUserId(userId);
        return orderConverter.toResponseList(orders);
    }

    @Override
    public OrderResponse getOrderById(Long userId, Long orderId) {
        getUser(userId);
        Order order = orderRepository.findByCheckoutUserIdAndId(userId, orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        return orderConverter.toResponse(order);
    }

    @Override
    @Transactional
    public OrderResponse cancelOrder(Long userId, Long orderId) {
        getUser(userId);
        Order order = orderRepository.findByCheckoutUserIdAndId(userId, orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        order.setOrderStatus(OrderStatus.CANCELLED);
        Order savedOrder = orderRepository.save(order);
        return orderConverter.toResponse(savedOrder);
    }

    @Override
    public List<OrderItemResponse> getOrderItems(Long userId, Long orderId) {
        getUser(userId);
        orderRepository.findByCheckoutUserIdAndId(userId, orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        List<OrderItem> orderItems = orderItemRepository.findByOrderCheckoutUserIdAndOrderId(userId, orderId);
        return orderItemConverter.toResponseList(orderItems);
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}
