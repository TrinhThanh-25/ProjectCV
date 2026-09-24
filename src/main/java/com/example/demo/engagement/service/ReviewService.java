package com.example.demo.engagement.service;

import com.example.demo.engagement.dto.request.ReviewRequest;
import com.example.demo.engagement.dto.response.ReviewResponse;
import java.util.List;

public interface ReviewService {
    List<ReviewResponse> getReviewsByProductId(Long productId);

    ReviewResponse getReviewById(Long productId, Long reviewId);

    ReviewResponse createReview(Long userId, Long orderId, Long orderItemId, ReviewRequest reviewRequest);

    ReviewResponse getOrderItemReview(Long userId, Long orderId, Long orderItemId);

    List<ReviewResponse> getReviewsByUserId(Long userId);

    ReviewResponse getReviewByUserIdAndId(Long userId, Long reviewId);

    ReviewResponse updateReview(Long userId, Long reviewId, ReviewRequest reviewRequest);

    void deleteReview(Long userId, Long reviewId);
}
