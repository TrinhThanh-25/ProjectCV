package com.example.demo.engagement.service;

import com.example.demo.engagement.repository.RatingStatistics;
import java.util.List;
import java.util.Map;

public interface ReviewStatisticsService {
    Map<Long, RatingStatistics> getProductStatistics(List<Long> productIds);
    Map<Long, RatingStatistics> getShopStatistics(List<Long> shopIds);

    double getProductRating(Long productId);

    long getProductReviewCount(Long productId);

    double getShopRating(Long shopId);

    long getShopReviewCount(Long shopId);
}
