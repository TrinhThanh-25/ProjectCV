package com.example.demo.order.repository;

import com.example.demo.order.entity.Order;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<Order, Long> {
    List<Order> findByCheckoutUserId(Long userId);

    Optional<Order> findByCheckoutUserIdAndId(Long userId, Long orderId);

    List<Order> findByShopOwnerId(Long userId);

    Optional<Order> findByShopOwnerIdAndId(Long userId, Long orderId);
}
