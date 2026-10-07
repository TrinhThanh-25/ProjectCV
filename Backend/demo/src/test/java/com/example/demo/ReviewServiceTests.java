package com.example.demo;

import com.example.demo.catalog.entity.Product;
import com.example.demo.catalog.service.ProductAccessService;
import com.example.demo.order.service.OrderServiceImpl;
import com.example.demo.order.repository.OrderRepository;
import com.example.demo.order.converter.OrderConverter;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.catalog.repository.ProductRepository;
import com.example.demo.engagement.converter.ReviewConverter;
import com.example.demo.engagement.dto.request.ReviewRequest;
import com.example.demo.engagement.entity.Review;
import com.example.demo.engagement.repository.ReviewRepository;
import com.example.demo.engagement.service.ReviewServiceImpl;
import com.example.demo.order.entity.Checkout;
import com.example.demo.order.entity.Order;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.order.repository.OrderItemRepository;
import com.example.demo.shop.enums.ShopStatus;
import com.example.demo.payment.service.PaymentService;
import com.example.demo.shipping.service.ShippingService;
import com.example.demo.user.entity.User;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ReviewServiceTests {
    private final ReviewRepository reviews = mock(ReviewRepository.class);
    private final ProductRepository products = mock(ProductRepository.class);
    private final OrderItemRepository items = mock(OrderItemRepository.class);
    private final ReviewServiceImpl service = new ReviewServiceImpl(
            reviews, new ProductAccessService(products),
            new OrderServiceImpl(
                    mock(OrderRepository.class),
                    items,
                    new OrderConverter(),
                    mock(ShippingService.class),
                    mock(PaymentService.class)
            ),
            new ReviewConverter()
    );

    @ParameterizedTest
    @EnumSource(value = OrderStatus.class, names = {"DELIVERED", "COMPLETED"})
    void ownerCanReviewReceivedOrder(OrderStatus status) {
        OrderItem item = ownedItem(status);
        when(reviews.save(any())).thenAnswer(call -> call.getArgument(0));
        var response = service.createReview(1L, 2L, 3L, request(5));
        assertEquals(1L, response.getUserId());
        assertEquals(3L, response.getOrderItemId());
        assertEquals(5, response.getRating());
        assertNotNull(response.getCreatedAt());
        assertEquals("buyer", response.getAuthor().getUsername());
        assertEquals(item.getProductNameSnapshot(), response.getProductName());
        assertEquals("Blue", response.getVariantOptions());
        assertEquals(4L, response.getProductId());
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatus.class, names = {"DELIVERED", "COMPLETED"}, mode = EnumSource.Mode.EXCLUDE)
    void otherOrderStatesCannotBeReviewed(OrderStatus status) {
        ownedItem(status);
        assertEquals(409, assertThrows(ResponseStatusException.class,
                () -> service.createReview(1L, 2L, 3L, request(5))).getStatusCode().value());
        verify(reviews, never()).save(any());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = {0, -1, 6})
    void invalidRatingsAreRejectedBeforeQuerying(Integer rating) {
        assertEquals(400, assertThrows(ResponseStatusException.class,
                () -> service.createReview(1L, 2L, 3L, request(rating))).getStatusCode().value());
        verifyNoInteractions(items, reviews);
    }

    @Test
    void cannotCreateOrUpdateAnotherUsersReview() {
        assertEquals(404, assertThrows(ResponseStatusException.class,
                () -> service.createReview(9L, 2L, 3L, request(5))).getStatusCode().value());
        assertEquals(404, assertThrows(ResponseStatusException.class,
                () -> service.updateReviewForOrderItem(9L, 2L, 3L, request(5))).getStatusCode().value());
        verify(reviews, never()).save(any());
    }

    @Test
    void duplicateReviewIsRejected() {
        ownedItem(OrderStatus.COMPLETED);
        when(reviews.existsByOrderItemId(3L)).thenReturn(true);
        assertEquals(409, assertThrows(ResponseStatusException.class,
                () -> service.createReview(1L, 2L, 3L, request(5))).getStatusCode().value());
        verify(reviews, never()).save(any());
    }

    @Test
    void updatePreservesAuthorOrderItemAndCreationTime() {
        OrderItem item = ownedItem(OrderStatus.COMPLETED);
        Review review = new Review();
        review.setId(8L);
        review.setOrderItem(item);
        review.setUser(item.getOrder().getCheckout().getUser());
        LocalDateTime createdAt = LocalDateTime.of(2026, 1, 1, 0, 0);
        review.setCreatedAt(createdAt);
        when(reviews.findByUserIdAndOrderItemOrderIdAndOrderItemId(1L, 2L, 3L))
                .thenReturn(Optional.of(review));
        when(reviews.save(review)).thenReturn(review);
        var response = service.updateReviewForOrderItem(1L, 2L, 3L, request(4));
        assertEquals(4, response.getRating());
        assertEquals(createdAt, response.getCreatedAt());
        assertEquals(1L, response.getUserId());
        assertEquals(3L, response.getOrderItemId());
    }

    @Test
    void unavailableProductDoesNotExposeReviews() {
        assertEquals(404, assertThrows(ResponseStatusException.class,
                () -> service.getReviewsForProduct(4L)).getStatusCode().value());
        verifyNoInteractions(reviews);
    }

    @Test
    void activeProductWithoutReviewsReturnsEmptyList() {
        when(products.findByIdAndProductStatusAndShopShopStatus(4L, ProductStatus.ACTIVE, ShopStatus.ACTIVE))
                .thenReturn(Optional.of(new Product()));
        when(reviews.findByOrderItemProductVariantProductId(4L)).thenReturn(List.of());
        assertTrue(service.getReviewsForProduct(4L).isEmpty());
    }

    private ReviewRequest request(Integer rating) {
        ReviewRequest request = new ReviewRequest();
        request.setRating(rating);
        request.setComment("Review");
        return request;
    }

    private OrderItem ownedItem(OrderStatus status) {
        User user = new User();
        user.setId(1L);
        user.setUsername("buyer");
        Checkout checkout = new Checkout();
        checkout.setUser(user);
        Order order = new Order();
        order.setId(2L);
        order.setCheckout(checkout);
        order.setOrderStatus(status);
        Product product = new Product();
        product.setId(4L);
        ProductVariant variant = new ProductVariant();
        variant.setProduct(product);
        OrderItem item = new OrderItem();
        item.setId(3L);
        item.setOrder(order);
        item.setProductVariant(variant);
        item.setProductNameSnapshot("Purchased product");
        item.setVariantOptionsSnapshot("Blue");
        when(items.findByOrderCheckoutUserIdAndOrderIdAndId(1L, 2L, 3L)).thenReturn(Optional.of(item));
        return item;
    }
}
