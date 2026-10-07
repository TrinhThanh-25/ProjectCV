package com.example.demo.shop.service;

import com.example.demo.shop.entity.Shop;
import com.example.demo.shop.dto.response.ShopSummaryResponse;
import java.util.Optional;
import com.example.demo.shop.dto.response.ShopResponse;

public interface ShopService {
    ShopResponse getShop(Long userId, Long shopId);
    Shop getActiveShop(Long shopId);

    Optional<Shop> findOwnedShop(Long userId);

    ShopSummaryResponse getShopSummary(Shop shop);

}
