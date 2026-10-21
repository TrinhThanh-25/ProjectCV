package com.example.demo.engagement.service;

import com.example.demo.engagement.repository.ReviewRepository;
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
        Double rating = reviewRepository.findAverageRatingByProductId(productId);
        return rating == null ? 0.0 : rating;
    }

    @Override
    @Transactional(readOnly = true)
    public long getProductReviewCount(Long productId) {
        return reviewRepository.countByOrderItemProductVariantProductId(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public double getShopRating(Long shopId) {
        Double rating = reviewRepository.findAverageRatingByShopId(shopId);
        return rating == null ? 0.0 : rating;
    }

    @Override
    @Transactional(readOnly = true)
    public long getShopReviewCount(Long shopId) {
        return reviewRepository.countByOrderItemProductVariantProductShopId(shopId);
    }
}
