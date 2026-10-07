package com.example.demo.order.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

import com.example.demo.order.entity.Order;

public interface OrderRepository extends JpaRepository<Order, Long> {
    @EntityGraph(attributePaths = {"checkout", "shop", "orderItems"})
    Optional<Order> findByCheckoutUserIdAndId(Long userId, Long orderId);

    @EntityGraph(attributePaths = {"checkout", "shop", "orderItems"})
    List<Order> findByCheckoutUserIdOrderByPlacedAtDescIdDesc(Long userId);

}
