package com.example.demo.engagement.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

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
    void findByOrderItemProductVariantProductId_shouldFetchReviewImages() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.COMPLETED);
        reviews.review(purchase, 4);
        flushAndClear();
        List<Review> listed = repository.findByOrderItemProductVariantProductId(
            purchase.catalog().productId()
        );

        assertThat(listed.size()).isEqualTo(1);
        assertThat(Hibernate.isInitialized(listed.getFirst().getImageUrls())).isTrue();
    }

    @Test
    void findByUserIdAndOrderItemOrderIdAndOrderItemId_shouldFetchOwnedReviewAssociations() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.COMPLETED);
        reviews.review(purchase, 4);
        Review review = repository
            .findByUserIdAndOrderItemOrderIdAndOrderItemId(
                purchase.userId(),
                purchase.orderId(),
                purchase.itemId()
            )
            .orElseThrow();

        assertThat(Hibernate.isInitialized(review.getUser())).isTrue();
        assertThat(Hibernate.isInitialized(review.getImageUrls())).isTrue();
        assertThat(Hibernate.isInitialized(review.getOrderItem().getProductVariant())).isTrue();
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
    void countByOrderItemProductVariantProductShopId_shouldCountShopReviews() {
        ProductFixtures.Catalog catalog = products.catalog();
        Long user = users.user();
        reviews.review(orders.purchase(user, catalog, OrderStatus.COMPLETED), 4);
        reviews.review(orders.purchase(user, catalog, OrderStatus.DELIVERED), 2);

        assertThat(
            repository.countByOrderItemProductVariantProductShopId(catalog.shopId())
        ).isEqualTo(2);
    }

    @Test
    void countByOrderItemProductVariantProductId_shouldCountProductReviews() {
        ProductFixtures.Catalog catalog = products.catalog();
        Long user = users.user();
        reviews.review(orders.purchase(user, catalog, OrderStatus.COMPLETED), 4);
        reviews.review(orders.purchase(user, catalog, OrderStatus.DELIVERED), 2);

        assertThat(
            repository.countByOrderItemProductVariantProductId(catalog.productId())
        ).isEqualTo(2);
    }

    @Test
    void findAverageRatingByProductId_shouldAverageProductReviews() {
        ProductFixtures.Catalog catalog = products.catalog();
        Long user = users.user();
        reviews.review(orders.purchase(user, catalog, OrderStatus.COMPLETED), 4);
        reviews.review(orders.purchase(user, catalog, OrderStatus.DELIVERED), 2);

        assertThat(repository.findAverageRatingByProductId(catalog.productId())).isEqualTo(3.0);
    }

    @Test
    void findAverageRatingByProductId_shouldReturnNull_whenNoReviewsExist() {
        assertThat(repository.findAverageRatingByProductId(-1L)).isNull();
    }

    @Test
    void findAverageRatingByShopId_shouldAverageShopReviews() {
        ProductFixtures.Catalog catalog = products.catalog();
        Long user = users.user();
        reviews.review(orders.purchase(user, catalog, OrderStatus.COMPLETED), 4);
        reviews.review(orders.purchase(user, catalog, OrderStatus.DELIVERED), 2);

        assertThat(repository.findAverageRatingByShopId(catalog.shopId())).isEqualTo(3.0);
    }

    @Test
    void findAverageRatingByShopId_shouldReturnNull_whenNoReviewsExist() {
        assertThat(repository.findAverageRatingByShopId(-1L)).isNull();
    }
}
