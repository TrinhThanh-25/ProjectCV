package com.example.demo.engagement.service;

import com.example.demo.engagement.repository.ReviewRepository;
import com.example.demo.engagement.repository.UserShopFollowRepository;
import com.example.demo.shop.enums.ShopStatus;
import org.springframework.stereotype.Service;

@Service
public class EngagementStatisticsService {
    private final ReviewRepository reviewRepository;
    private final UserShopFollowRepository userShopFollowRepository;

    public EngagementStatisticsService(
            ReviewRepository reviewRepository,
            UserShopFollowRepository userShopFollowRepository) {
        this.reviewRepository = reviewRepository;
        this.userShopFollowRepository = userShopFollowRepository;
    }

    public double getProductRating(Long productId) {
        Double rating = reviewRepository.findAverageRatingByProductId(productId);
        return rating == null ? 0.0 : rating;
    }

    public long getProductReviewCount(Long productId) {
        return reviewRepository.countByOrderItemProductVariantProductId(productId);
    }

    public double getShopRating(Long shopId) {
        Double rating = reviewRepository.findAverageRatingByShopId(shopId);
        return rating == null ? 0.0 : rating;
    }

    public long getShopReviewCount(Long shopId) {
        return reviewRepository.countByOrderItemProductVariantProductShopId(shopId);
    }

    public long getShopFollowerCount(Long shopId) {
        return userShopFollowRepository.countByShopId(shopId);
    }

    public long getActiveShopFollowingCount(Long userId) {
        return userShopFollowRepository.countByUserIdAndShopShopStatus(userId, ShopStatus.ACTIVE);
    }

    public boolean isFollowing(Long userId, Long shopId) {
        return userId != null && userShopFollowRepository.existsByUserIdAndShopId(userId, shopId);
    }
}
