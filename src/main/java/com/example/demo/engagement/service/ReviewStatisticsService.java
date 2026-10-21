package com.example.demo.engagement.service;

public interface ReviewStatisticsService {
    double getProductRating(Long productId);

    long getProductReviewCount(Long productId);

    double getShopRating(Long shopId);

    long getShopReviewCount(Long shopId);
}
