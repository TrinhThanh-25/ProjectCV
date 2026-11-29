package com.example.demo.engagement.repository;

import com.example.demo.engagement.entity.Review;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReviewRepository extends JpaRepository<Review, Long>, org.springframework.data.jpa.repository.JpaSpecificationExecutor<Review> {
    @Override
    @EntityGraph(attributePaths={"user","orderItem.productVariant.product"})
    Page<Review> findAll(org.springframework.data.jpa.domain.Specification<Review> spec, Pageable pageable);

    @Query("SELECT r.orderItem.productVariant.product.id AS id, AVG(r.rating) AS rating, " +
        "COUNT(r) AS count FROM Review r WHERE r.orderItem.productVariant.product.id IN :ids " +
        "GROUP BY r.orderItem.productVariant.product.id")
    List<RatingStatistics> findProductStatistics(@Param("ids") List<Long> ids);

    @Query("SELECT r.orderItem.productVariant.product.shop.id AS id, AVG(r.rating) AS rating, " +
        "COUNT(r) AS count FROM Review r WHERE r.orderItem.productVariant.product.shop.id IN :ids " +
        "GROUP BY r.orderItem.productVariant.product.shop.id")
    List<RatingStatistics> findShopStatistics(@Param("ids") List<Long> ids);

    boolean existsByOrderItemId(Long orderItemId);

    @EntityGraph(attributePaths = { "user", "orderItem.productVariant.product" })
    Page<Review> findByOrderItemProductVariantProductId(Long productId, Pageable pageable);

    @EntityGraph(attributePaths = "images")
    List<Review> findWithImagesByIdIn(List<Long> reviewIds);

    @Lock(LockModeType.OPTIMISTIC)
    Optional<Review> findByUserIdAndOrderItemOrderIdAndOrderItemId(
        Long userId,
        Long orderId,
        Long orderItemId
    );

}
