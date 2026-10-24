package com.example.demo.engagement.service;

import com.example.demo.catalog.service.ProductService;
import com.example.demo.common.converter.PageConverter;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.common.response.PageResponse;
import com.example.demo.engagement.converter.ReviewConverter;
import com.example.demo.engagement.dto.request.ReviewRequest;
import com.example.demo.engagement.dto.response.ReviewResponse;
import com.example.demo.engagement.entity.Review;
import com.example.demo.engagement.repository.ReviewRepository;
import com.example.demo.engagement.validator.ReviewValidator;
import com.example.demo.media.entity.ImageUpload;
import com.example.demo.media.service.ImageReferenceService;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.order.service.OrderItemService;
import com.example.demo.user.entity.User;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReviewServiceImpl implements ReviewService {

    @PersistenceContext
    private EntityManager entityManager;

    private final ReviewRepository reviewRepository;
    private final ProductService productService;
    private final OrderItemService orderItemService;
    private final ReviewConverter reviewConverter;
    private final ImageReferenceService imageReferenceService;
    private final ReviewValidator reviewValidator;

    public ReviewServiceImpl(
        ReviewRepository reviewRepository,
        ProductService productService,
        OrderItemService orderItemService,
        ReviewConverter reviewConverter,
        ImageReferenceService imageReferenceService,
        ReviewValidator reviewValidator
    ) {
        this.reviewRepository = reviewRepository;
        this.productService = productService;
        this.orderItemService = orderItemService;
        this.reviewConverter = reviewConverter;
        this.imageReferenceService = imageReferenceService;
        this.reviewValidator = reviewValidator;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ReviewResponse> getReviewsForProduct(Long productId, Pageable pageable) {
        productService.getProductEntity(productId);
        Page<Review> reviews = reviewRepository.findByOrderItemProductVariantProductId(productId, pageable);
        if (reviews.hasContent()) {
            reviewRepository.findWithImagesByIdIn(reviews.getContent().stream().map(Review::getId).toList());
        }
        return PageConverter.toResponse(reviews, reviewConverter.toResponseList(reviews.getContent()));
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
        reviewValidator.validateNotReviewed(orderItemId);
        Review review = reviewConverter.toEntity(reviewRequest);
        review.setImages(imageReferenceService.getImageUploadEntities(userId, reviewRequest.getImageIds()));
        review.setUser(user);
        review.setOrderItem(orderItem);
        review.setCreatedAt(Instant.now());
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
        Review review = lockReviewResources(userId, orderId, orderItemId);
        List<ImageUpload> images = imageReferenceService.getImageUploadEntities(userId, reviewRequest.getImageIds());
        reviewConverter.updateEntity(reviewRequest, review);
        review.getImages().clear();
        review.getImages().addAll(images);
        review = reviewRepository.save(review);
        return reviewConverter.toResponse(review);
    }

    private Review lockReviewResources(Long userId, Long orderId, Long orderItemId) {
        Review review = reviewRepository
            .findByUserIdAndOrderItemOrderIdAndOrderItemId(userId, orderId, orderItemId)
            .orElseThrow(() -> new ResourceNotFoundException("Review not found"));
        entityManager.refresh(review);
        return review;
    }
}
