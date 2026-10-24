package com.example.demo.engagement.service;

import com.example.demo.common.response.PageResponse;
import com.example.demo.engagement.dto.request.ReviewRequest;
import com.example.demo.engagement.dto.response.ReviewResponse;
import org.springframework.data.domain.Pageable;

public interface ReviewService {
    PageResponse<ReviewResponse> getReviewsForProduct(Long productId, Pageable pageable);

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
