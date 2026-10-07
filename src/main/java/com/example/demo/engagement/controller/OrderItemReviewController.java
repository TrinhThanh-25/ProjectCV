package com.example.demo.engagement.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.engagement.dto.request.ReviewRequest;
import com.example.demo.engagement.dto.response.ReviewResponse;
import com.example.demo.engagement.service.ReviewService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/me/orders/{orderId}/items/{orderItemId}/review")
@PreAuthorize("hasAuthority('REVIEW_MANAGE')")
public class OrderItemReviewController {
    private final ReviewService reviewService;

    public OrderItemReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @PostMapping
    public ResponseEntity<ReviewResponse> createReview(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long orderId,
            @PathVariable Long orderItemId,
            @Valid @RequestBody ReviewRequest reviewRequest) {
        Long userId = Long.valueOf(jwt.getClaim("userId").toString());
        ReviewResponse response =
                reviewService.createReview(
                        userId,
                        orderId,
                        orderItemId,
                        reviewRequest
                );
        return ResponseEntity.ok(response);
    }

    @PutMapping
    public ResponseEntity<ReviewResponse> updateReview(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long orderId,
            @PathVariable Long orderItemId,
            @Valid @RequestBody ReviewRequest reviewRequest) {
        Long userId = Long.valueOf(jwt.getClaim("userId").toString());
        ReviewResponse response =
                reviewService.updateReviewForOrderItem(
                        userId,
                        orderId,
                        orderItemId,
                        reviewRequest
                );
        return ResponseEntity.ok(response);
    }
}
