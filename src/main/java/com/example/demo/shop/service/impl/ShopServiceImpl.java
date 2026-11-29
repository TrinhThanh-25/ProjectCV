package com.example.demo.shop.service.impl;

import com.example.demo.catalog.service.ProductStatisticsService;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.engagement.repository.RatingStatistics;
import com.example.demo.engagement.service.ReviewStatisticsService;
import com.example.demo.engagement.service.UserShopFollowStatisticsService;
import com.example.demo.shop.converter.ShopConverter.SummaryStatistics;
import com.example.demo.shop.converter.ShopConverter;
import com.example.demo.shop.dto.response.ShopResponse;
import com.example.demo.shop.dto.response.ShopSummaryResponse;
import com.example.demo.shop.entity.Shop;
import com.example.demo.shop.enums.ShopStatus;
import com.example.demo.shop.repository.ShopRepository;
import com.example.demo.shop.service.ShopService;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
        RatingStatistics statistics = reviewStatisticsService.getShopStatistics(List.of(shopId)).get(shopId);
        return shopConverter.toResponse(
            shop,
            followStatisticsService.getShopFollowerCount(shopId),
            followStatisticsService.isFollowing(userId, shopId),
            statistics == null ? 0.0 : statistics.getRating(),
            statistics == null ? 0L : statistics.getCount(),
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
        if (shops.isEmpty()) {
            return List.of();
        }
        List<Long> shopIds = shops.stream().map(Shop::getId).distinct().toList();
        Map<Long, Long> followers = followStatisticsService.getShopFollowerCounts(shopIds);
        Map<Long, RatingStatistics> ratings = reviewStatisticsService.getShopStatistics(shopIds);
        Map<Long, Long> productCounts = productStatisticsService.getProductCountsForShops(shopIds);
        Map<Long, SummaryStatistics> statistics = new LinkedHashMap<>();
        for (Long shopId : shopIds) {
            RatingStatistics rating = ratings.get(shopId);
            statistics.put(shopId, new SummaryStatistics(
                followers.getOrDefault(shopId, 0L),
                rating == null ? 0.0 : rating.getRating(),
                rating == null ? 0L : rating.getCount(),
                productCounts.getOrDefault(shopId, 0L)
            ));
        }
        return shopConverter.toSummaryResponseList(shops, statistics);
    }
}
