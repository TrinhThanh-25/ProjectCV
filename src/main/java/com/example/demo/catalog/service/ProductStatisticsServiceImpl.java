package com.example.demo.catalog.service;

import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.catalog.repository.ProductRepository;
import com.example.demo.shop.enums.ShopStatus;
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
        return productRepository.countByShopIdAndProductStatusAndShopShopStatus(
            shopId,
            ProductStatus.ACTIVE,
            ShopStatus.ACTIVE
        );
    }
}
