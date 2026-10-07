package com.example.demo.catalog.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.demo.catalog.entity.Product;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.shop.enums.ShopStatus;

public interface ProductRepository extends JpaRepository<Product, Long> {
    long countByShopIdAndProductStatusAndShopShopStatus(
            Long shopId,
            ProductStatus productStatus,
            ShopStatus shopStatus);

    List<Product> findByProductStatusAndShopShopStatus(
            ProductStatus productStatus,
            ShopStatus shopStatus);

    List<Product> findByProductStatusAndShopShopStatusAndShopId(
            ProductStatus productStatus,
            ShopStatus shopStatus,
            Long shopId);

    Optional<Product> findByIdAndProductStatusAndShopShopStatus(
            Long productId,
            ProductStatus productStatus,
            ShopStatus shopStatus);

}
