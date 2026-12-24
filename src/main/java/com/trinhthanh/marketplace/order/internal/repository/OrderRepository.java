package com.trinhthanh.marketplace.order.internal.repository;

import com.trinhthanh.marketplace.order.internal.entity.Order;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Orders with their items. */
public interface OrderRepository extends JpaRepository<Order, UUID> {}
