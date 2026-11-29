package com.example.demo.catalog.service.impl;

import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.catalog.repository.ProductRepository;
import com.example.demo.catalog.service.ProductStatisticsService;
import com.example.demo.common.repository.EntityCount;
import com.example.demo.shop.enums.ShopStatus;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProductStatisticsServiceImpl implements ProductStatisticsService {

    private final ProductRepository productRepository;

    @Override
    @Transactional(readOnly = true)
    public long getProductCountForShop(Long shopId) {
        return getProductCountsForShops(List.of(shopId)).getOrDefault(shopId, 0L);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, Long> getProductCountsForShops(List<Long> shopIds) {
        if (shopIds.isEmpty()) {
            return Map.of();
        }
        return productRepository.countProductsByShopIds(shopIds, ProductStatus.ACTIVE, ShopStatus.ACTIVE)
            .stream().collect(Collectors.toMap(EntityCount::getId, EntityCount::getCount));
    }
}
