package com.example.demo.engagement.repository;

import com.example.demo.engagement.entity.Review;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReviewRepository extends JpaRepository<Review, Long> {
    boolean existsByOrderItemId(Long orderItemId);

    @EntityGraph(attributePaths = { "user", "imageUrls", "orderItem.productVariant" })
    List<Review> findByOrderItemProductVariantProductId(Long productId);

    @EntityGraph(attributePaths = { "user", "imageUrls", "orderItem.productVariant" })
    Optional<Review> findByUserIdAndOrderItemOrderIdAndOrderItemId(
        Long userId,
        Long orderId,
        Long orderItemId
    );

    long countByOrderItemProductVariantProductShopId(Long shopId);

    long countByOrderItemProductVariantProductId(Long productId);

    @Query(
        "SELECT AVG(review.rating) FROM Review review " +
            "WHERE review.orderItem.productVariant.product.id = :productId"
    )
    Double findAverageRatingByProductId(@Param("productId") Long productId);

    @Query(
        "SELECT AVG(review.rating) FROM Review review " +
            "WHERE review.orderItem.productVariant.product.shop.id = :shopId"
    )
    Double findAverageRatingByShopId(@Param("shopId") Long shopId);
}
