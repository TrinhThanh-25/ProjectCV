package com.example.demo.order.repository;

import com.example.demo.common.repository.EntityCount;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.order.enums.OrderStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {
    @Query("SELECT i.productVariant.product.id AS id, SUM(i.quantity) AS count FROM OrderItem i " +
        "WHERE i.productVariant.product.id IN :ids AND i.order.orderStatus = :status " +
        "GROUP BY i.productVariant.product.id")
    List<EntityCount> sumQuantitiesByProductIds(@Param("ids") List<Long> ids,
        @Param("status") OrderStatus status);

    @EntityGraph(attributePaths = { "order.checkout.user", "productVariant" })
    Optional<OrderItem> findByOrderCheckoutUserIdAndOrderIdAndId(
        Long userId,
        Long orderId,
        Long orderItemId
    );

}
