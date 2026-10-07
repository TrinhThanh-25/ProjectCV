package com.example.demo.engagement.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

import com.example.demo.catalog.service.ProductAccessService;
import com.example.demo.engagement.converter.ReviewConverter;
import com.example.demo.engagement.dto.request.ReviewRequest;
import com.example.demo.engagement.dto.response.ReviewResponse;
import com.example.demo.engagement.entity.Review;
import com.example.demo.engagement.repository.ReviewRepository;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.order.service.OrderService;
import com.example.demo.user.entity.User;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ReviewServiceImpl implements ReviewService {
    private final ReviewRepository reviewRepository;
    private final ProductAccessService productAccessService;
    private final OrderService orderService;
    private final ReviewConverter reviewConverter;

    public ReviewServiceImpl(
            ReviewRepository reviewRepository,
            ProductAccessService productAccessService,
            OrderService orderService,
            ReviewConverter reviewConverter) {
        this.reviewRepository = reviewRepository;
        this.productAccessService = productAccessService;
        this.orderService = orderService;
        this.reviewConverter = reviewConverter;
    }

    @Override
    public List<ReviewResponse> getReviewsForProduct(Long productId) {
        productAccessService.findPublicProduct(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        return reviewRepository.findByOrderItemProductVariantProductId(productId).stream()
                .map(reviewConverter::toResponse)
                .toList();
    }

    @Override
    public ReviewResponse createReview(
            Long userId,
            Long orderId,
            Long orderItemId,
            ReviewRequest reviewRequest) {
        validateRequest(reviewRequest);
        OrderItem orderItem = orderService.getReviewableOrderItem(userId, orderId, orderItemId);
        User user = orderItem.getOrder().getCheckout().getUser();
        if (reviewRepository.existsByOrderItemId(orderItemId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Order item already reviewed");
        }
        Review review = reviewConverter.toEntity(reviewRequest);
        review.setUser(user);
        review.setOrderItem(orderItem);
        review.setCreatedAt(LocalDateTime.now());
        review = reviewRepository.save(review);
        return reviewConverter.toResponse(review);
    }

    @Override
    public ReviewResponse updateReviewForOrderItem(
            Long userId,
            Long orderId,
            Long orderItemId,
            ReviewRequest reviewRequest) {
        validateRequest(reviewRequest);
        orderService.getReviewableOrderItem(userId, orderId, orderItemId);
        Review review = reviewRepository.findByUserIdAndOrderItemOrderIdAndOrderItemId(
                        userId,
                        orderId,
                        orderItemId
                )
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review not found"));
        reviewConverter.updateEntity(reviewRequest, review);
        review = reviewRepository.save(review);
        return reviewConverter.toResponse(review);
    }

    private void validateRequest(ReviewRequest request) {
        if (request == null || request.getRating() == null
                || request.getRating() < 1 || request.getRating() > 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rating must be between 1 and 5");
        }
    }
}
