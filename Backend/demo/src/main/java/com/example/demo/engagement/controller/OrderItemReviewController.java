package com.example.demo.engagement.controller;

import com.example.demo.engagement.dto.request.ReviewRequest;
import com.example.demo.engagement.dto.response.ReviewResponse;
import com.example.demo.engagement.service.ReviewService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me/orders/{orderId}/items/{orderItemId}/review")
public class OrderItemReviewController {
    private final ReviewService reviewService;

    public OrderItemReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @PostMapping
    public ResponseEntity<ReviewResponse> createReview(
            @PathVariable Long orderId,
            @PathVariable Long orderItemId,
            @Valid @RequestBody ReviewRequest reviewRequest) {
        Long userId = null;
        ReviewResponse response =
                reviewService.createReview(userId, orderId, orderItemId, reviewRequest);
        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<ReviewResponse> getReview(
            @PathVariable Long orderId,
            @PathVariable Long orderItemId) {
        Long userId = null;
        ReviewResponse response = reviewService.getOrderItemReview(userId, orderId, orderItemId);
        return ResponseEntity.ok(response);
    }
}
