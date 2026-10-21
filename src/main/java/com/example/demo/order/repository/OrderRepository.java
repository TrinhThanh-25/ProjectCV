package com.example.demo.order.repository;

import com.example.demo.order.entity.Order;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<Order, Long> {
    @EntityGraph(
        attributePaths = { "checkout", "shop", "orderItems.productVariant", "orderItems.review" }
    )
    Optional<Order> findByCheckoutUserIdAndId(Long userId, Long orderId);

    @EntityGraph(
        attributePaths = { "checkout", "shop", "orderItems.productVariant", "orderItems.review" }
    )
    List<Order> findByCheckoutUserIdOrderByPlacedAtDescIdDesc(Long userId);
}
