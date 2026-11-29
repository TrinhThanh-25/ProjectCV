package com.example.demo.catalog.repository;

import com.example.demo.catalog.entity.Inventory;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.shop.enums.ShopStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductVariantRepository extends JpaRepository<ProductVariant, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT inventory FROM Inventory inventory WHERE inventory.productVariant.id = :variantId")
    Optional<Inventory> findInventoryForUpdateByProductVariantId(@Param("variantId") Long variantId);

    @EntityGraph(attributePaths = { "inventory", "product.shop" })
    List<ProductVariant> findByProductIdIn(List<Long> productIds);

    @EntityGraph(attributePaths = { "inventory", "product.shop" })
    Optional<ProductVariant> findByIdAndProductProductStatusAndProductShopShopStatus(
        Long productVariantId,
        ProductStatus productStatus,
        ShopStatus shopStatus
    );
}
