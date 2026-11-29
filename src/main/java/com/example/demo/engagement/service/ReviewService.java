package com.example.demo.engagement.service;

import com.example.demo.common.response.PageResponse;
import com.example.demo.engagement.dto.request.ReviewRequest;
import com.example.demo.engagement.dto.response.ReviewResponse;
import org.springframework.data.domain.Pageable;

public interface ReviewService {
    PageResponse<ReviewResponse> getReviewsForProduct(Long productId, Pageable pageable);

    PageResponse<ReviewResponse> getReviewsForProduct(Long productId, org.springframework.data.domain.Pageable pageable, com.example.demo.engagement.dto.request.ReviewFilter filter);
    com.example.demo.engagement.dto.response.ReviewStatisticsResponse getStatistics(Long productId);

    ReviewResponse createReview(
        Long userId,
        Long orderId,
        Long orderItemId,
        ReviewRequest reviewRequest
    );

    ReviewResponse updateReviewForOrderItem(
        Long userId,
        Long orderId,
        Long orderItemId,
        ReviewRequest reviewRequest
    );
}
