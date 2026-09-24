package com.example.demo.engagement.repository;

import com.example.demo.engagement.entity.Review;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReviewRepository extends JpaRepository<Review, Long> {
    List<Review> findByOrderItemProductVariantProductId(Long productId);

    Optional<Review> findByIdAndOrderItemProductVariantProductId(Long reviewId, Long productId);

    Optional<Review> findByUserIdAndOrderItemOrderIdAndOrderItemId(
            Long userId,
            Long orderId,
            Long orderItemId);

    List<Review> findByUserId(Long userId);

    Optional<Review> findByUserIdAndId(Long userId, Long reviewId);

    long countByOrderItemProductVariantProductShopId(Long shopId);

    @Query(
            "SELECT AVG(review.rating) FROM Review review "
                    + "WHERE review.orderItem.productVariant.product.shop.id = :shopId"
    )
    Double findAverageRatingByShopId(@Param("shopId") Long shopId);
}
