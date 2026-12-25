package com.trinhthanh.marketplace.review.internal.web.buyer.controller;

import com.trinhthanh.marketplace.identity.api.CurrentUserApi;
import com.trinhthanh.marketplace.platform.api.IdempotentRequest;
import com.trinhthanh.marketplace.review.internal.service.ReviewService;
import com.trinhthanh.marketplace.review.internal.web.buyer.request.CreateReviewRequest;
import com.trinhthanh.marketplace.review.internal.web.buyer.request.EditReviewRequest;
import com.trinhthanh.marketplace.review.internal.web.buyer.response.ReviewResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The caller's own Reviews. Creating one requires an {@code Idempotency-Key}; editing one takes none, as a repeat of the same body changes nothing more. The Buyer is always the caller, never a body field (security.md#authorization). */
@RestController
@RequestMapping("/api/v1/me/reviews")
class ReviewController {

    private final ReviewService reviews;
    private final CurrentUserApi currentUser;
    private final ImageUrls imageUrls;

    ReviewController(ReviewService reviews, CurrentUserApi currentUser, ImageUrls imageUrls) {
        this.reviews = reviews;
        this.currentUser = currentUser;
        this.imageUrls = imageUrls;
    }

    @ApiResponse(responseCode = "200", description = "The edited Review")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "404", description = "REVIEW_NOT_FOUND: unknown or someone else's", content = @Content)
    @ApiResponse(responseCode = "409", description = "CONCURRENT_MODIFICATION", content = @Content)
    @ApiResponse(responseCode = "422", description = "REVIEW_WINDOW_CLOSED or REVIEW_IMAGE_INVALID", content = @Content)
    @PutMapping("/{reviewId}")
    ReviewResponse edit(@PathVariable UUID reviewId, @Valid @RequestBody EditReviewRequest request) {
        return ReviewResponse.from(reviews.edit(currentUser.id(), reviewId, request.details()), imageUrls);
    }

    @ApiResponse(responseCode = "201", description = "The created Review")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(
            responseCode = "404",
            description = "REVIEW_ORDER_ITEM_NOT_FOUND: unknown, someone else's, or its Order is not completed",
            content = @Content)
    @ApiResponse(responseCode = "409", description = "REVIEW_ALREADY_EXISTS", content = @Content)
    @ApiResponse(
            responseCode = "422",
            description = "REVIEW_WINDOW_CLOSED, REVIEW_IMAGE_INVALID or IDEMPOTENCY_KEY_PAYLOAD_MISMATCH",
            content = @Content)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ReviewResponse create(@Valid @RequestBody CreateReviewRequest request, IdempotentRequest key) {
        return ReviewResponse.from(
                reviews.create(currentUser.id(), request.orderItemId(), request.details(), key), imageUrls);
    }
}
