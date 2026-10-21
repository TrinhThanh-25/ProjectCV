package com.example.demo.engagement.converter;

import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.engagement.dto.request.ReviewRequest;
import com.example.demo.engagement.dto.response.ReviewResponse;
import com.example.demo.engagement.entity.Review;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.user.converter.UserConverter;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ReviewConverter {

    private final UserConverter userConverter;

    public Review toEntity(ReviewRequest reviewRequest) {
        return Review.builder()
            .rating(reviewRequest.getRating())
            .comment(reviewRequest.getComment())
            .imageUrls(copyImageUrls(reviewRequest.getImageUrls()))
            .build();
    }

    public ReviewResponse toResponse(Review review) {
        ReviewResponse.ReviewResponseBuilder reviewResponseBuilder = ReviewResponse.builder()
            .id(review.getId())
            .rating(review.getRating())
            .comment(review.getComment())
            .createdAt(review.getCreatedAt())
            .imageUrls(copyImageUrls(review.getImageUrls()))
            .orderItemId(review.getOrderItem() == null ? null : review.getOrderItem().getId())
            .userId(review.getUser() == null ? null : review.getUser().getId());
        if (review.getUser() != null) {
            reviewResponseBuilder.author(userConverter.toSummaryResponse(review.getUser()));
        }
        OrderItem orderItem = review.getOrderItem();
        if (orderItem != null) {
            reviewResponseBuilder
                .productName(orderItem.getProductNameSnapshot())
                .variantOptions(orderItem.getVariantOptionsSnapshot());
            ProductVariant variant = orderItem.getProductVariant();
            if (variant != null && variant.getProduct() != null) {
                reviewResponseBuilder.productId(variant.getProduct().getId());
            }
        }
        return reviewResponseBuilder.build();
    }

    public List<ReviewResponse> toResponseList(List<Review> reviews) {
        return reviews.stream().map(this::toResponse).toList();
    }

    public void updateEntity(ReviewRequest reviewRequest, Review review) {
        review.setRating(reviewRequest.getRating());
        review.setComment(reviewRequest.getComment());
        review.setImageUrls(copyImageUrls(reviewRequest.getImageUrls()));
    }

    private List<String> copyImageUrls(List<String> imageUrls) {
        return imageUrls == null ? new ArrayList<>() : new ArrayList<>(imageUrls);
    }
}
