package com.example.demo.catalog.repository;

import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.shop.enums.ShopStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductVariantRepository extends JpaRepository<ProductVariant, Long> {
    @EntityGraph(attributePaths = { "inventory", "product.shop" })
    List<ProductVariant> findByProductId(Long productId);

    @EntityGraph(attributePaths = { "inventory", "product.shop" })
    Optional<ProductVariant> findByIdAndProductProductStatusAndProductShopShopStatus(
        Long productVariantId,
        ProductStatus productStatus,
        ShopStatus shopStatus
    );
}
