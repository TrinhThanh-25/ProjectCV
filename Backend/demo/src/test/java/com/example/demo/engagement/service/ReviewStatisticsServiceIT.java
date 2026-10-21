package com.example.demo.engagement.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.engagement.ReviewFixtures;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.order.enums.OrderStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ReviewStatisticsServiceIT extends ServiceIntegrationSupport {

    private UserFixtures users;

    private ProductFixtures products;

    private OrderFixtures orders;

    private ReviewFixtures reviews;

    @Autowired
    ReviewStatisticsService service;

    @BeforeEach
    void setUpFixtures() {
        users = new UserFixtures(entityManager, transactionManager);
        products = new ProductFixtures(entityManager, transactionManager);
        orders = new OrderFixtures(entityManager, transactionManager);
        reviews = new ReviewFixtures(entityManager, transactionManager);
    }

    @Test
    void getProductRating_shouldReturnZero_whenNoReviewsExist() {
        ProductFixtures.Catalog catalog = products.catalog();
        Long user = users.user();

        assertThat(service.getProductRating(catalog.productId())).isEqualTo(0.0);
    }

    @Test
    void getProductRating_shouldAverageCompletedAndDeliveredOrderReviews() {
        ProductFixtures.Catalog catalog = products.catalog();
        Long user = users.user();
        reviews.review(orders.purchase(user, catalog, OrderStatus.COMPLETED), 5);
        reviews.review(orders.purchase(user, catalog, OrderStatus.DELIVERED), 3);

        assertThat(service.getProductRating(catalog.productId())).isEqualTo(4.0);
    }

    @Test
    void getProductReviewCount_shouldCountPersistedReviews() {
        ProductFixtures.Catalog catalog = products.catalog();
        Long user = users.user();
        reviews.review(orders.purchase(user, catalog, OrderStatus.COMPLETED), 5);
        reviews.review(orders.purchase(user, catalog, OrderStatus.DELIVERED), 3);

        assertThat(service.getProductReviewCount(catalog.productId())).isEqualTo(2);
    }

    @Test
    void getShopRating_shouldReturnZero_whenNoReviewsExist() {
        ProductFixtures.Catalog catalog = products.catalog();
        Long user = users.user();

        assertThat(service.getShopRating(catalog.shopId())).isEqualTo(0.0);
    }

    @Test
    void getShopRating_shouldAverageCompletedAndDeliveredOrderReviews() {
        ProductFixtures.Catalog catalog = products.catalog();
        Long user = users.user();
        reviews.review(orders.purchase(user, catalog, OrderStatus.COMPLETED), 5);
        reviews.review(orders.purchase(user, catalog, OrderStatus.DELIVERED), 3);

        assertThat(service.getShopRating(catalog.shopId())).isEqualTo(4.0);
    }

    @Test
    void getShopReviewCount_shouldCountPersistedReviews() {
        ProductFixtures.Catalog catalog = products.catalog();
        Long user = users.user();
        reviews.review(orders.purchase(user, catalog, OrderStatus.COMPLETED), 5);
        reviews.review(orders.purchase(user, catalog, OrderStatus.DELIVERED), 3);

        assertThat(service.getShopReviewCount(catalog.shopId())).isEqualTo(2);
    }
}
