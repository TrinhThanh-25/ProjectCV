package com.example.demo.engagement.service;

import com.example.demo.engagement.converter.ReviewConverter;
import com.example.demo.engagement.dto.response.ReviewResponse;
import com.example.demo.engagement.dto.request.ReviewRequest;
import com.example.demo.engagement.entity.Review;
import com.example.demo.engagement.repository.ReviewRepository;
import com.example.demo.catalog.repository.ProductRepository;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.order.repository.OrderItemRepository;
import com.example.demo.order.repository.OrderRepository;
import com.example.demo.user.entity.User;
import com.example.demo.user.repository.UserRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReviewServiceImpl implements ReviewService {
    private final ReviewRepository reviewRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final ReviewConverter reviewConverter;

    public ReviewServiceImpl(
            ReviewRepository reviewRepository,
            UserRepository userRepository,
            ProductRepository productRepository,
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            ReviewConverter reviewConverter) {
        this.reviewRepository = reviewRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.reviewConverter = reviewConverter;
    }

    @Override
    public List<ReviewResponse> getReviewsByProductId(Long productId) {
        productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        List<Review> reviews = reviewRepository.findByOrderItemProductVariantProductId(productId);
        return reviewConverter.toResponseList(reviews);
    }

    @Override
    public ReviewResponse getReviewById(Long productId, Long reviewId) {
        productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        Review review = reviewRepository.findByIdAndOrderItemProductVariantProductId(reviewId, productId)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found"));
        return reviewConverter.toResponse(review);
    }

    @Override
    @Transactional
    public ReviewResponse createReview(
            Long userId,
            Long orderId,
            Long orderItemId,
            ReviewRequest reviewRequest) {
        User user = getUser(userId);
        orderRepository.findByCheckoutUserIdAndId(userId, orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        OrderItem orderItem = orderItemRepository.findByOrderCheckoutUserIdAndOrderIdAndId(
                        userId,
                        orderId,
                        orderItemId
                )
                .orElseThrow(() -> new ResourceNotFoundException("Order item not found"));
        if (reviewRepository.findByUserIdAndOrderItemOrderIdAndOrderItemId(userId, orderId, orderItemId)
                .isPresent()) {
            throw new IllegalStateException("Order item already reviewed");
        }
        Review review = reviewConverter.toEntity(reviewRequest);
        review.setUser(user);
        review.setOrderItem(orderItem);
        review = reviewRepository.save(review);
        return reviewConverter.toResponse(review);
    }

    @Override
    public ReviewResponse getOrderItemReview(Long userId, Long orderId, Long orderItemId) {
        getUser(userId);
        orderRepository.findByCheckoutUserIdAndId(userId, orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        Review review = reviewRepository.findByUserIdAndOrderItemOrderIdAndOrderItemId(
                userId,
                orderId,
                orderItemId
        )
                .orElseThrow(() -> new ResourceNotFoundException("Review not found"));
        return reviewConverter.toResponse(review);
    }

    @Override
    public List<ReviewResponse> getReviewsByUserId(Long userId) {
        getUser(userId);
        return reviewConverter.toResponseList(reviewRepository.findByUserId(userId));
    }

    @Override
    public ReviewResponse getReviewByUserIdAndId(Long userId, Long reviewId) {
        getUser(userId);
        Review review = reviewRepository.findByUserIdAndId(userId, reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found"));
        return reviewConverter.toResponse(review);
    }

    @Override
    @Transactional
    public ReviewResponse updateReview(Long userId, Long reviewId, ReviewRequest reviewRequest) {
        getUser(userId);
        Review review = reviewRepository.findByUserIdAndId(userId, reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found"));
        reviewConverter.updateEntity(reviewRequest, review);
        review = reviewRepository.save(review);
        return reviewConverter.toResponse(review);
    }

    @Override
    @Transactional
    public void deleteReview(Long userId, Long reviewId) {
        getUser(userId);
        Review review = reviewRepository.findByUserIdAndId(userId, reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found"));
        reviewRepository.delete(review);
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}
