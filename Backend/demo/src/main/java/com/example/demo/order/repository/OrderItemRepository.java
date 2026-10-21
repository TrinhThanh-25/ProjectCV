package com.example.demo.order.repository;

import com.example.demo.order.entity.OrderItem;
import com.example.demo.order.enums.OrderStatus;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {
    @EntityGraph(attributePaths = { "order.checkout.user", "productVariant" })
    Optional<OrderItem> findByOrderCheckoutUserIdAndOrderIdAndId(
        Long userId,
        Long orderId,
        Long orderItemId
    );

    @Query(
        "SELECT COALESCE(SUM(orderItem.quantity), 0) FROM OrderItem orderItem " +
            "WHERE orderItem.productVariant.product.id = :productId " +
            "AND orderItem.order.orderStatus = :orderStatus"
    )
    Long sumQuantityByProductIdAndOrderStatus(
        @Param("productId") Long productId,
        @Param("orderStatus") OrderStatus orderStatus
    );
}
