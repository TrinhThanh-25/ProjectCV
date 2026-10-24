package com.example.demo.shop.service;

import com.example.demo.shop.dto.response.ShopResponse;
import com.example.demo.shop.dto.response.ShopSummaryResponse;
import com.example.demo.shop.entity.Shop;
import java.util.List;
import java.util.Optional;

public interface ShopService {
    ShopResponse getShop(Long userId, Long shopId);

    Shop getShopEntity(Long shopId);

    Optional<Shop> getOwnedShopEntity(Long userId);

    ShopSummaryResponse getShopSummary(Shop shop);

    List<ShopSummaryResponse> getShopSummaries(List<Shop> shops);
}
