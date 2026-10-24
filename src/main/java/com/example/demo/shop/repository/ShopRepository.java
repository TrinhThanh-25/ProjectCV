package com.example.demo.shop.repository;

import com.example.demo.shop.entity.Shop;
import com.example.demo.shop.enums.ShopStatus;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShopRepository extends JpaRepository<Shop, Long> {
    Optional<Shop> findByOwnerId(Long userId);

    Optional<Shop> findByIdAndShopStatus(Long shopId, ShopStatus shopStatus);
}
