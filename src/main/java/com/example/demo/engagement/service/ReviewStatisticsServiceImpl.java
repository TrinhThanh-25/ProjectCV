package com.example.demo.engagement.service;

import com.example.demo.engagement.repository.RatingStatistics;
import com.example.demo.engagement.repository.ReviewRepository;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ReviewStatisticsServiceImpl implements ReviewStatisticsService {

    private final ReviewRepository reviewRepository;

    @Override
    @Transactional(readOnly = true)
    public double getProductRating(Long productId) {
        RatingStatistics statistics = getProductStatistics(List.of(productId)).get(productId);
        return statistics == null ? 0.0 : statistics.getRating();
    }

    @Override
    @Transactional(readOnly = true)
    public long getProductReviewCount(Long productId) {
        RatingStatistics statistics = getProductStatistics(List.of(productId)).get(productId);
        return statistics == null ? 0L : statistics.getCount();
    }

    @Override
    @Transactional(readOnly = true)
    public double getShopRating(Long shopId) {
        RatingStatistics statistics = getShopStatistics(List.of(shopId)).get(shopId);
        return statistics == null ? 0.0 : statistics.getRating();
    }

    @Override
    @Transactional(readOnly = true)
    public long getShopReviewCount(Long shopId) {
        RatingStatistics statistics = getShopStatistics(List.of(shopId)).get(shopId);
        return statistics == null ? 0L : statistics.getCount();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, RatingStatistics> getProductStatistics(List<Long> productIds) {
        if (productIds.isEmpty()) {
            return Map.of();
        }
        return reviewRepository.findProductStatistics(productIds).stream()
            .collect(Collectors.toMap(RatingStatistics::getId, Function.identity()));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, RatingStatistics> getShopStatistics(List<Long> shopIds) {
        if (shopIds.isEmpty()) {
            return Map.of();
        }
        return reviewRepository.findShopStatistics(shopIds).stream()
            .collect(Collectors.toMap(RatingStatistics::getId, Function.identity()));
    }
}
