package com.example.demo.catalog.repository;

import com.example.demo.catalog.entity.Product;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.common.repository.EntityCount;
import com.example.demo.shop.enums.ShopStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long> {
    @EntityGraph(attributePaths="shop")
    List<Product> findByIdIn(List<Long> ids);
    @Query("SELECT p.shop.id AS id, COUNT(p) AS count FROM Product p " +
        "WHERE p.shop.id IN :shopIds AND p.productStatus = :productStatus " +
        "AND p.shop.shopStatus = :shopStatus GROUP BY p.shop.id")
    List<EntityCount> countProductsByShopIds(@Param("shopIds") List<Long> shopIds,
        @Param("productStatus") ProductStatus productStatus, @Param("shopStatus") ShopStatus shopStatus);

    Page<Product> findByProductStatusAndShopShopStatus(
        ProductStatus productStatus,
        ShopStatus shopStatus,
        Pageable pageable
    );

    Page<Product> findByProductStatusAndShopShopStatusAndShopId(
        ProductStatus productStatus,
        ShopStatus shopStatus,
        Long shopId,
        Pageable pageable
    );

    @EntityGraph(attributePaths = "images")
    List<Product> findWithImagesByIdIn(List<Long> productIds);

    Optional<Product> findByIdAndProductStatusAndShopShopStatus(
        Long productId,
        ProductStatus productStatus,
        ShopStatus shopStatus
    );

    @EntityGraph(attributePaths = { "shop", "category", "images", "variants", "variants.images" })
    Optional<Product> findDetailByIdAndProductStatusAndShopShopStatus(
        Long productId,
        ProductStatus productStatus,
        ShopStatus shopStatus
    );
}
