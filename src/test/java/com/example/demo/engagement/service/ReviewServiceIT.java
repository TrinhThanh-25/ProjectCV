package com.example.demo.engagement.service;

import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.common.exception.BusinessConflictException;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.engagement.dto.request.ReviewRequest;
import com.example.demo.engagement.dto.response.ReviewResponse;
import com.example.demo.engagement.entity.Review;
import com.example.demo.engagement.exception.OrderItemNotReviewableException;
import com.example.demo.fixture.engagement.ReviewFixtures;
import com.example.demo.fixture.media.ImageUploadFixtures;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.testdata.engagement.EngagementTestData;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ReviewServiceIT extends ServiceIntegrationSupport {

    private OrderFixtures orders;

    private ReviewFixtures reviews;

    @Autowired
    ReviewService service;

    @BeforeEach
    void setUpFixtures() {
        orders = new OrderFixtures(entityManager, transactionManager);
        reviews = new ReviewFixtures(entityManager, transactionManager);
    }

    @Test
    void createReview_shouldPersistAuthorAvatarAndHistoricalSnapshots() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.COMPLETED);
        Long avatar = new ImageUploadFixtures(entityManager, transactionManager).image(purchase.userId());
        jdbc.update(
            "UPDATE users SET profile_image_id=? WHERE id=?",
            avatar,
            purchase.userId()
        );
        ReviewRequest request = persistReviewRequest(4, purchase.userId());

        ReviewResponse created = service.createReview(
            purchase.userId(),
            purchase.orderId(),
            purchase.itemId(),
            request
        );
        ReviewResponse loaded = service
            .getReviewsForProduct(purchase.catalog().productId(), pageable()).content()
            .getFirst();

        assertThat(loaded.getId()).isEqualTo(created.getId());
        assertThat(loaded.getAuthor().getProfileImageId()).isEqualTo(avatar);
        assertThat(loaded.getProductName()).isEqualTo("Historical product");
        assertThat(loaded.getImageIds().size()).isEqualTo(1);
    }

    @Test
    void createReview_shouldRejectDuplicateReview() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.DELIVERED);
        reviews.review(purchase, 3);
        ReviewRequest request = persistReviewRequest(4, purchase.userId());

        assertThrows(BusinessConflictException.class, () ->
            service.createReview(
                purchase.userId(),
                purchase.orderId(),
                purchase.itemId(),
                request
            )
        );
    }

    @Test
    void createReview_shouldRejectPendingOrder() {
        OrderFixtures.Purchase pending = orders.purchase(OrderStatus.PENDING);
        ReviewRequest request = persistReviewRequest(4, pending.userId());

        assertThrows(OrderItemNotReviewableException.class, () ->
            service.createReview(pending.userId(), pending.orderId(), pending.itemId(), request)
        );
    }

    @Test
    void updateReviewForOrderItem_shouldPersistUpdatedRating() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.COMPLETED);
        reviews.review(purchase, 4);
        ReviewRequest request = persistReviewRequest(5, purchase.userId());

        service.updateReviewForOrderItem(
            purchase.userId(),
            purchase.orderId(),
            purchase.itemId(),
            request
        );

        assertThat(
            service.getReviewsForProduct(purchase.catalog().productId(), pageable()).content().getFirst().getRating()
        ).isEqualTo(5);
    }

    @Test
    void updateReviewForOrderItem_shouldRejectForeignReview() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.DELIVERED);
        reviews.review(purchase, 3);
        ReviewRequest request = persistReviewRequest(5, purchase.userId());

        assertThrows(ResourceNotFoundException.class, () ->
            service.updateReviewForOrderItem(-1L, purchase.orderId(), purchase.itemId(), request)
        );
    }

    private ReviewRequest persistReviewRequest(int rating, Long userId) {
        Long imageId = new ImageUploadFixtures(entityManager, transactionManager).image(userId);
        return EngagementTestData.reviewRequest(rating, "Review comment", List.of(imageId));
    }
}
