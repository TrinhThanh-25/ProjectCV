package com.example.demo.catalog.repository;

import com.example.demo.catalog.entity.Product;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.shop.enums.ShopStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {
    long countByShopIdAndProductStatusAndShopShopStatus(
        Long shopId,
        ProductStatus productStatus,
        ShopStatus shopStatus
    );

    @EntityGraph(attributePaths = "imageUrls")
    List<Product> findByProductStatusAndShopShopStatus(
        ProductStatus productStatus,
        ShopStatus shopStatus
    );

    @EntityGraph(attributePaths = "imageUrls")
    List<Product> findByProductStatusAndShopShopStatusAndShopId(
        ProductStatus productStatus,
        ShopStatus shopStatus,
        Long shopId
    );

    Optional<Product> findByIdAndProductStatusAndShopShopStatus(
        Long productId,
        ProductStatus productStatus,
        ShopStatus shopStatus
    );

    @EntityGraph(attributePaths = { "shop", "category", "imageUrls" })
    Optional<Product> findDetailByIdAndProductStatusAndShopShopStatus(
        Long productId,
        ProductStatus productStatus,
        ShopStatus shopStatus
    );
}
