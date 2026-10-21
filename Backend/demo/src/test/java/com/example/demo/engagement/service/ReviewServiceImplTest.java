package com.example.demo.engagement.service;

import static com.example.demo.testdata.engagement.EngagementTestData.review;
import static com.example.demo.testdata.engagement.EngagementTestData.reviewRequest;
import static com.example.demo.testdata.order.OrderTestData.orderItem;
import static com.example.demo.testdata.order.OrderTestData.reviewableOrderItem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.example.demo.catalog.service.ProductService;
import com.example.demo.common.exception.BusinessConflictException;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.engagement.converter.ReviewConverter;
import com.example.demo.engagement.dto.request.ReviewRequest;
import com.example.demo.engagement.dto.response.ReviewResponse;
import com.example.demo.engagement.entity.Review;
import com.example.demo.engagement.exception.OrderItemNotReviewableException;
import com.example.demo.engagement.repository.ReviewRepository;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.order.service.OrderItemService;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReviewServiceImplTest {

    @Mock
    ReviewRepository reviewRepository;

    @Mock
    ProductService productService;

    @Mock
    OrderItemService orderItemService;

    @Mock
    ReviewConverter reviewConverter;

    @InjectMocks
    ReviewServiceImpl service;

    @Test
    void getReviewsForProduct_shouldReturnReviews_whenProductExists() {
        List<Review> reviews = List.of(review());
        when(reviewRepository.findByOrderItemProductVariantProductId(3L)).thenReturn(reviews);
        List<ReviewResponse> responses = List.of(new ReviewResponse());
        when(reviewConverter.toResponseList(reviews)).thenReturn(responses);

        assertThat(service.getReviewsForProduct(3L)).isSameAs(responses);

        verify(productService).getProductEntity(3L);
    }

    @Test
    void createReview_shouldAssociateAuthorAndOwnedOrderItem() {
        OrderItem item = item();
        ReviewRequest request = reviewRequest();
        Review review = new Review();
        when(orderItemService.getOrderItemEntity(1L, 6L, 9L)).thenReturn(item);
        when(reviewConverter.toEntity(request)).thenReturn(review);
        when(reviewRepository.save(review)).thenReturn(review);
        service.createReview(1L, 6L, 9L, request);

        assertThat(review.getOrderItem()).isSameAs(item);
        assertThat(review.getUser()).isSameAs(item.getOrder().getCheckout().getUser());
        assertThat(review.getCreatedAt()).isNotNull();

        verify(orderItemService).validateReviewableOrderItem(item);
        verify(reviewConverter).toResponse(review);
    }

    @Test
    void createReview_shouldRejectDuplicateWithoutSaving() {
        when(orderItemService.getOrderItemEntity(1L, 6L, 9L)).thenReturn(item());
        when(reviewRepository.existsByOrderItemId(9L)).thenReturn(true);

        assertThrows(BusinessConflictException.class, () ->
            service.createReview(1L, 6L, 9L, new ReviewRequest())
        );

        verifyNoInteractions(reviewConverter);
        verify(reviewRepository, never()).save(any());
    }

    @Test
    void createReview_shouldRejectReview_whenOrderItemIsNotReviewable() {
        OrderItem item = orderItem();
        item.setId(9L);
        when(orderItemService.getOrderItemEntity(1L, 6L, 9L)).thenReturn(item);
        doThrow(new OrderItemNotReviewableException("Pending"))
            .when(orderItemService)
            .validateReviewableOrderItem(item);

        assertThrows(OrderItemNotReviewableException.class, () ->
            service.createReview(1L, 6L, 9L, new ReviewRequest())
        );

        verifyNoInteractions(reviewRepository, reviewConverter);
    }

    @Test
    void updateReviewForOrderItem_shouldUpdateOnlyOwnedReview() {
        OrderItem item = item();
        when(orderItemService.getOrderItemEntity(1L, 6L, 9L)).thenReturn(item);
        Review review = review();
        ReviewRequest request = reviewRequest();
        when(reviewRepository.findByUserIdAndOrderItemOrderIdAndOrderItemId(1L, 6L, 9L)).thenReturn(
            Optional.of(review)
        );
        when(reviewRepository.save(review)).thenReturn(review);
        service.updateReviewForOrderItem(1L, 6L, 9L, request);

        verify(reviewConverter).updateEntity(request, review);
        verify(reviewConverter).toResponse(review);
    }

    @Test
    void updateReviewForOrderItem_shouldRejectUpdate_whenReviewDoesNotExist() {
        assertThrows(ResourceNotFoundException.class, () ->
            service.updateReviewForOrderItem(1L, 6L, 9L, new ReviewRequest())
        );

        verify(reviewRepository, never()).save(any());
        verifyNoInteractions(reviewConverter);
    }

    private OrderItem item() {
        OrderItem item = reviewableOrderItem();
        item.setId(9L);
        return item;
    }
}
