package com.example.demo.shop.service;

import com.example.demo.catalog.service.ProductStatisticsService;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.engagement.service.ReviewStatisticsService;
import com.example.demo.engagement.service.UserShopFollowStatisticsService;
import com.example.demo.shop.converter.ShopConverter;
import com.example.demo.shop.converter.ShopConverter.SummaryStatistics;
import com.example.demo.shop.dto.response.ShopResponse;
import com.example.demo.shop.dto.response.ShopSummaryResponse;
import com.example.demo.shop.entity.Shop;
import com.example.demo.shop.enums.ShopStatus;
import com.example.demo.shop.repository.ShopRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ShopServiceImpl implements ShopService {

    private final ShopRepository shopRepository;
    private final ReviewStatisticsService reviewStatisticsService;
    private final UserShopFollowStatisticsService followStatisticsService;
    private final ProductStatisticsService productStatisticsService;
    private final ShopConverter shopConverter;

    @Override
    @Transactional(readOnly = true)
    public ShopResponse getShop(Long userId, Long shopId) {
        Shop shop = getShopEntity(shopId);
        return shopConverter.toResponse(
            shop,
            followStatisticsService.getShopFollowerCount(shopId),
            followStatisticsService.isFollowing(userId, shopId),
            reviewStatisticsService.getShopRating(shopId),
            reviewStatisticsService.getShopReviewCount(shopId),
            productStatisticsService.getProductCountForShop(shopId)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Shop getShopEntity(Long shopId) {
        return shopRepository
            .findByIdAndShopStatus(shopId, ShopStatus.ACTIVE)
            .orElseThrow(() -> new ResourceNotFoundException("Shop not found or inactive"));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Shop> getOwnedShopEntity(Long userId) {
        return shopRepository.findByOwnerId(userId);
    }

    @Override
    @Transactional(readOnly = true)
    public ShopSummaryResponse getShopSummary(Shop shop) {
        return getShopSummaries(List.of(shop)).getFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShopSummaryResponse> getShopSummaries(List<Shop> shops) {
        return shopConverter.toSummaryResponseList(shops, shop ->
            new SummaryStatistics(
                followStatisticsService.getShopFollowerCount(shop.getId()),
                reviewStatisticsService.getShopRating(shop.getId()),
                reviewStatisticsService.getShopReviewCount(shop.getId()),
                productStatisticsService.getProductCountForShop(shop.getId())
            )
        );
    }
}
