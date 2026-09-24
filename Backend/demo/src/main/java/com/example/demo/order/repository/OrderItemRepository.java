package com.example.demo.order.repository;

import com.example.demo.order.entity.OrderItem;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {
    List<OrderItem> findByOrderCheckoutUserIdAndOrderId(Long userId, Long orderId);

    Optional<OrderItem> findByOrderCheckoutUserIdAndOrderIdAndId(Long userId, Long orderId, Long orderItemId);
}
