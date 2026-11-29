package com.example.demo.order.repository;

import com.example.demo.order.entity.Order;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface OrderRepository extends JpaRepository<Order, Long>, org.springframework.data.jpa.repository.JpaSpecificationExecutor<Order> {
    @Override
    @EntityGraph(attributePaths={"checkout","shop"})
    Page<Order> findAll(org.springframework.data.jpa.domain.Specification<Order> spec, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Order> findForUpdateByCheckoutUserIdAndId(Long userId, Long orderId);

    @EntityGraph(
        attributePaths = { "checkout", "shop", "orderItems.productVariant", "orderItems.review" }
    )
    Optional<Order> findByCheckoutUserIdAndId(Long userId, Long orderId);

    @EntityGraph(attributePaths = { "checkout", "shop" })
    Page<Order> findByCheckoutUserId(Long userId, Pageable pageable);

    @EntityGraph(attributePaths = { "orderItems.productVariant", "orderItems.review" })
    List<Order> findWithOrderItemsByIdIn(List<Long> orderIds);
}
