package com.example.demo.engagement.service;

import com.example.demo.catalog.service.ProductService;
import com.example.demo.common.exception.BusinessConflictException;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.engagement.converter.ReviewConverter;
import com.example.demo.engagement.dto.request.ReviewRequest;
import com.example.demo.engagement.dto.response.ReviewResponse;
import com.example.demo.engagement.entity.Review;
import com.example.demo.engagement.repository.ReviewRepository;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.order.service.OrderItemService;
import com.example.demo.user.entity.User;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReviewServiceImpl implements ReviewService {

    private final ReviewRepository reviewRepository;
    private final ProductService productService;
    private final OrderItemService orderItemService;
    private final ReviewConverter reviewConverter;

    public ReviewServiceImpl(
        ReviewRepository reviewRepository,
        ProductService productService,
        OrderItemService orderItemService,
        ReviewConverter reviewConverter
    ) {
        this.reviewRepository = reviewRepository;
        this.productService = productService;
        this.orderItemService = orderItemService;
        this.reviewConverter = reviewConverter;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReviewResponse> getReviewsForProduct(Long productId) {
        productService.getProductEntity(productId);
        return reviewConverter.toResponseList(
            reviewRepository.findByOrderItemProductVariantProductId(productId)
        );
    }

    @Override
    @Transactional
    public ReviewResponse createReview(
        Long userId,
        Long orderId,
        Long orderItemId,
        ReviewRequest reviewRequest
    ) {
        OrderItem orderItem = orderItemService.getOrderItemEntity(userId, orderId, orderItemId);
        orderItemService.validateReviewableOrderItem(orderItem);
        User user = orderItem.getOrder().getCheckout().getUser();
        validateNotReviewed(orderItemId);
        Review review = reviewConverter.toEntity(reviewRequest);
        review.setUser(user);
        review.setOrderItem(orderItem);
        review.setCreatedAt(LocalDateTime.now());
        review = reviewRepository.save(review);
        return reviewConverter.toResponse(review);
    }

    @Override
    @Transactional
    public ReviewResponse updateReviewForOrderItem(
        Long userId,
        Long orderId,
        Long orderItemId,
        ReviewRequest reviewRequest
    ) {
        orderItemService.validateReviewableOrderItem(
            orderItemService.getOrderItemEntity(userId, orderId, orderItemId)
        );
        Review review = getReviewEntity(userId, orderId, orderItemId);
        reviewConverter.updateEntity(reviewRequest, review);
        review = reviewRepository.save(review);
        return reviewConverter.toResponse(review);
    }

    private void validateNotReviewed(Long orderItemId) {
        if (reviewRepository.existsByOrderItemId(orderItemId)) {
            throw new BusinessConflictException("Order item already reviewed");
        }
    }

    private Review getReviewEntity(Long userId, Long orderId, Long orderItemId) {
        return reviewRepository
            .findByUserIdAndOrderItemOrderIdAndOrderItemId(userId, orderId, orderItemId)
            .orElseThrow(() -> new ResourceNotFoundException("Review not found"));
    }
}
