package com.example.demo.engagement.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import com.example.demo.engagement.application.ReviewCommandApplicationService;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.RequestHeader;
import com.example.demo.auth.util.JwtUtils;
import com.example.demo.engagement.dto.request.ReviewRequest;
import com.example.demo.engagement.dto.response.ReviewResponse;
import com.example.demo.engagement.service.ReviewService;
import jakarta.validation.Valid;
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

@RestController
@RequestMapping("/api/me/orders/{orderId}/items/{orderItemId}/review")
@PreAuthorize("hasAuthority('REVIEW_MANAGE')")
public class OrderItemReviewController {

    private final ReviewService reviewService;

    private final ReviewCommandApplicationService reviewCommands;

    public OrderItemReviewController(ReviewService reviewService, ReviewCommandApplicationService reviewCommands) {
        this.reviewCommands = reviewCommands;
        this.reviewService = reviewService;
    }

    @Operation(parameters = @Parameter(name = "Idempotency-Key", in = ParameterIn.HEADER,
        required = true, description = "Reuse the same key for the same logical command; success-only replay",
        schema = @Schema(type = "string", minLength = 1, maxLength = 128, pattern = "[A-Za-z0-9._:-]{1,128}")))
    @ApiResponse(responseCode = "200", description = "Original committed success",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ReviewResponse.class)))
    @PostMapping
    public ResponseEntity<byte[]> createReview(
        @AuthenticationPrincipal Jwt jwt, @PathVariable Long orderId, @PathVariable Long orderItemId,
        @Valid @RequestBody ReviewRequest reviewRequest, @RequestHeader HttpHeaders headers
    ) {
        return reviewCommands.create(JwtUtils.getUserId(jwt), orderId, orderItemId, reviewRequest, headers);
    }

    @PutMapping
    public ResponseEntity<ReviewResponse> updateReview(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable Long orderId,
        @PathVariable Long orderItemId,
        @Valid @RequestBody ReviewRequest reviewRequest
    ) {
        Long userId = JwtUtils.getUserId(jwt);
        ReviewResponse response = reviewService.updateReviewForOrderItem(
            userId,
            orderId,
            orderItemId,
            reviewRequest
        );
        return ResponseEntity.ok(response);
    }
}
