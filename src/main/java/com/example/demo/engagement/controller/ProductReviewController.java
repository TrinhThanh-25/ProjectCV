package com.example.demo.engagement.controller;

import com.example.demo.common.pagination.PaginationSupport;
import com.example.demo.common.response.PageResponse;
import com.example.demo.engagement.dto.response.ReviewResponse;
import com.example.demo.engagement.service.ReviewService;
import java.util.Map;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products/{productId}/reviews")
public class ProductReviewController {

    private static final Map<String, String> SORT_FIELDS = Map.of(
        "id", "id", "createdAt", "createdAt", "rating", "rating"
    );

    private final ReviewService reviewService;

    public ProductReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<ReviewResponse>> getProductReviews(
        @PathVariable Long productId,
        @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
        @RequestParam MultiValueMap<String, String> parameters
    ) {
        PageResponse<ReviewResponse> reviews = reviewService.getReviewsForProduct(
            productId, PaginationSupport.prepare(pageable, SORT_FIELDS, parameters)
        );
        return ResponseEntity.ok(reviews);
    }
}
