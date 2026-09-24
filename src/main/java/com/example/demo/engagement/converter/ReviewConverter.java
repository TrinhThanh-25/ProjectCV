package com.example.demo.engagement.converter;

import com.example.demo.engagement.dto.request.ReviewRequest;
import com.example.demo.engagement.dto.response.ReviewResponse;
import com.example.demo.engagement.entity.Review;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ReviewConverter {

    public Review toEntity(ReviewRequest reviewRequest) {
        Review review = new Review();
        review.setRating(reviewRequest.getRating());
        review.setComment(reviewRequest.getComment());
        review.setCreatedAt(reviewRequest.getCreatedAt());
        return review;
    }

    public ReviewResponse toResponse(Review review) {
        ReviewResponse reviewResponse = new ReviewResponse();
        reviewResponse.setId(review.getId());
        reviewResponse.setRating(review.getRating());
        reviewResponse.setComment(review.getComment());
        reviewResponse.setCreatedAt(review.getCreatedAt());
        reviewResponse.setOrderItemId(review.getOrderItem() == null ? null : review.getOrderItem().getId());
        reviewResponse.setUserId(review.getUser() == null ? null : review.getUser().getId());
        return reviewResponse;
    }

    public List<ReviewResponse> toResponseList(List<Review> reviews) {
        return reviews.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            ReviewRequest reviewRequest,
            Review review
    ) {
        review.setRating(reviewRequest.getRating());
        review.setComment(reviewRequest.getComment());
        review.setCreatedAt(reviewRequest.getCreatedAt());
    }
}
