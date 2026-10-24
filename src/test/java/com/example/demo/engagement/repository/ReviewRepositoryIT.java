package com.example.demo.engagement.repository;

import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.config.RepositoryIntegrationSupport;
import com.example.demo.engagement.entity.Review;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.engagement.ReviewFixtures;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.order.enums.OrderStatus;
import java.util.List;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ReviewRepositoryIT extends RepositoryIntegrationSupport {

    private UserFixtures users;

    private ProductFixtures products;

    private OrderFixtures orders;

    private ReviewFixtures reviews;

    @Autowired
    ReviewRepository repository;

    @BeforeEach
    void setUpFixtures() {
        users = new UserFixtures(entityManager, transactionManager);
        products = new ProductFixtures(entityManager, transactionManager);
        orders = new OrderFixtures(entityManager, transactionManager);
        reviews = new ReviewFixtures(entityManager, transactionManager);
    }

    @Test
    void existsByOrderItemId_shouldFindExistingReview() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.COMPLETED);
        reviews.review(purchase, 4);

        assertThat(repository.existsByOrderItemId(purchase.itemId())).isTrue();
    }

    @Test
    void findWithImagesByIdIn_shouldFetchImagesForPagedReviews() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.COMPLETED);
        reviews.review(purchase, 4);
        flushAndClear();
        List<Review> listed = repository.findByOrderItemProductVariantProductId(
            purchase.catalog().productId(), pageable()
        ).getContent();
        repository.findWithImagesByIdIn(listed.stream().map(Review::getId).toList());

        assertThat(listed.size()).isEqualTo(1);
        assertThat(Hibernate.isInitialized(listed.getFirst().getImages())).isTrue();
    }

    @Test
    void findByUserIdAndOrderItemOrderIdAndOrderItemId_shouldReturnOwnedReview() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.COMPLETED);
        reviews.review(purchase, 4);
        Review review = repository
            .findByUserIdAndOrderItemOrderIdAndOrderItemId(
                purchase.userId(),
                purchase.orderId(),
                purchase.itemId()
            )
            .orElseThrow();

        assertThat(review.getUser().getId()).isEqualTo(purchase.userId());
        assertThat(Hibernate.isInitialized(review.getImages())).isFalse();
        assertThat(review.getOrderItem().getId()).isEqualTo(purchase.itemId());
    }

    @Test
    void findByUserIdAndOrderItemOrderIdAndOrderItemId_shouldExcludeForeignReview() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.COMPLETED);
        reviews.review(purchase, 4);

        assertThat(
            repository
                .findByUserIdAndOrderItemOrderIdAndOrderItemId(
                    -1L,
                    purchase.orderId(),
                    purchase.itemId()
                )
                .isEmpty()
        ).isTrue();
    }

    @Test
    void findProductStatistics_shouldReturnRatingAndCountForRequestedProducts() {
        ProductFixtures.Catalog catalog = products.catalog();
        Long user = users.user();
        reviews.review(orders.purchase(user, catalog, OrderStatus.COMPLETED), 4);
        reviews.review(orders.purchase(user, catalog, OrderStatus.DELIVERED), 2);
        reviews.review(orders.purchase(OrderStatus.COMPLETED), 5);

        assertThat(repository.findProductStatistics(List.of(catalog.productId())))
            .singleElement().satisfies(statistics -> {
                assertThat(statistics.getId()).isEqualTo(catalog.productId());
                assertThat(statistics.getRating()).isEqualTo(3.0);
                assertThat(statistics.getCount()).isEqualTo(2L);
            });
    }

    @Test
    void findProductStatistics_shouldReturnEmpty_whenNoReviewsExist() {
        assertThat(repository.findProductStatistics(List.of(-1L))).isEmpty();
    }

    @Test
    void findShopStatistics_shouldReturnRatingAndCountForRequestedShops() {
        ProductFixtures.Catalog catalog = products.catalog();
        Long user = users.user();
        reviews.review(orders.purchase(user, catalog, OrderStatus.COMPLETED), 4);
        reviews.review(orders.purchase(user, catalog, OrderStatus.DELIVERED), 2);
        reviews.review(orders.purchase(OrderStatus.COMPLETED), 5);

        assertThat(repository.findShopStatistics(List.of(catalog.shopId())))
            .singleElement().satisfies(statistics -> {
                assertThat(statistics.getId()).isEqualTo(catalog.shopId());
                assertThat(statistics.getRating()).isEqualTo(3.0);
                assertThat(statistics.getCount()).isEqualTo(2L);
            });
    }

    @Test
    void findShopStatistics_shouldReturnEmpty_whenNoReviewsExist() {
        assertThat(repository.findShopStatistics(List.of(-1L))).isEmpty();
    }
}
