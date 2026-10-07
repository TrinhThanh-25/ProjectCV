package com.example.demo.shop.service;

import java.util.Optional;

import org.springframework.stereotype.Service;

import com.example.demo.catalog.service.ProductAccessService;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.engagement.service.EngagementStatisticsService;
import com.example.demo.shop.converter.ShopConverter;
import com.example.demo.shop.dto.response.ShopResponse;
import com.example.demo.shop.dto.response.ShopSummaryResponse;
import com.example.demo.shop.entity.Shop;
import com.example.demo.shop.enums.ShopStatus;
import com.example.demo.shop.repository.ShopRepository;

@Service
public class ShopServiceImpl implements ShopService {
    private final ShopRepository shopRepository;
    private final ProductAccessService productAccessService;
    private final EngagementStatisticsService engagementStatisticsService;
    private final ShopConverter shopConverter;

    public ShopServiceImpl(
            ShopRepository shopRepository,
            ProductAccessService productAccessService,
            EngagementStatisticsService engagementStatisticsService,
            ShopConverter shopConverter) {
        this.shopRepository = shopRepository;
        this.productAccessService = productAccessService;
        this.engagementStatisticsService = engagementStatisticsService;
        this.shopConverter = shopConverter;
    }

    @Override
    public ShopResponse getShop(Long userId, Long shopId) {
        Shop shop = getActiveShop(shopId);
        return shopConverter.toResponse(
                shop,
                engagementStatisticsService.getShopFollowerCount(shopId),
                engagementStatisticsService.isFollowing(userId, shopId),
                engagementStatisticsService.getShopRating(shopId),
                engagementStatisticsService.getShopReviewCount(shopId),
                productAccessService.countPublicProductsForShop(shopId)
        );
    }

    @Override
    public Shop getActiveShop(Long shopId) {
        return shopRepository.findByIdAndShopStatus(shopId, ShopStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Shop not found"));
    }

    @Override
    public Optional<Shop> findOwnedShop(Long userId) {
        return shopRepository.findByOwnerId(userId);
    }

    @Override
    public ShopSummaryResponse getShopSummary(Shop shop) {
        Long shopId = shop.getId();
        return shopConverter.toSummaryResponse(
                shop,
                engagementStatisticsService.getShopFollowerCount(shopId),
                engagementStatisticsService.getShopRating(shopId),
                engagementStatisticsService.getShopReviewCount(shopId),
                productAccessService.countPublicProductsForShop(shopId)
        );
    }
}
