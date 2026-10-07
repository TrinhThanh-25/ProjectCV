package com.example.demo.engagement.converter;

import com.example.demo.engagement.dto.request.ReviewRequest;
import com.example.demo.engagement.dto.response.ReviewResponse;
import com.example.demo.engagement.entity.Review;
import com.example.demo.user.dto.response.UserSummaryResponse;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ReviewConverter {

    public Review toEntity(ReviewRequest reviewRequest) {
        Review review = new Review();
        review.setRating(reviewRequest.getRating());
        review.setComment(reviewRequest.getComment());
        review.setImageUrls(copyImageUrls(reviewRequest.getImageUrls()));
        return review;
    }

    public ReviewResponse toResponse(Review review) {
        ReviewResponse reviewResponse = new ReviewResponse();
        reviewResponse.setId(review.getId());
        reviewResponse.setRating(review.getRating());
        reviewResponse.setComment(review.getComment());
        reviewResponse.setCreatedAt(review.getCreatedAt());
        reviewResponse.setImageUrls(copyImageUrls(review.getImageUrls()));
        reviewResponse.setOrderItemId(review.getOrderItem() == null ? null : review.getOrderItem().getId());
        reviewResponse.setUserId(review.getUser() == null ? null : review.getUser().getId());
        if (review.getUser() != null) {
            UserSummaryResponse author = new UserSummaryResponse();
            author.setId(review.getUser().getId());
            author.setUsername(review.getUser().getUsername());
            author.setDisplayName(review.getUser().getDisplayName());
            reviewResponse.setAuthor(author);
        }
        if (review.getOrderItem() != null) {
            reviewResponse.setProductName(review.getOrderItem().getProductNameSnapshot());
            reviewResponse.setVariantOptions(review.getOrderItem().getVariantOptionsSnapshot());
            if (review.getOrderItem().getProductVariant() != null
                    && review.getOrderItem().getProductVariant().getProduct() != null) {
                reviewResponse.setProductId(review.getOrderItem().getProductVariant().getProduct().getId());
            }
        }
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
        review.setImageUrls(copyImageUrls(reviewRequest.getImageUrls()));
    }

    private List<String> copyImageUrls(List<String> imageUrls) {
        return imageUrls == null ? List.of() : List.copyOf(imageUrls);
    }
}
