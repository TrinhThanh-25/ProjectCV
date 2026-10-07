package com.example.demo.engagement.service;

import java.util.List;

import com.example.demo.engagement.dto.request.ReviewRequest;
import com.example.demo.engagement.dto.response.ReviewResponse;

public interface ReviewService {
    List<ReviewResponse> getReviewsForProduct(Long productId);

    ReviewResponse createReview(
            Long userId,
            Long orderId,
            Long orderItemId,
            ReviewRequest reviewRequest);

    ReviewResponse updateReviewForOrderItem(
            Long userId,
            Long orderId,
            Long orderItemId,
            ReviewRequest reviewRequest);
}
