package com.example.demo.order.repository;

import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.config.RepositoryIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.engagement.ReviewFixtures;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.order.entity.Order;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.order.enums.OrderStatus;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.time.ZoneOffset;
import java.util.List;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class OrderRepositoryIT extends RepositoryIntegrationSupport {

    private UserFixtures users;

    private ProductFixtures products;

    private OrderFixtures orders;

    private ReviewFixtures reviews;

    @Autowired
    OrderRepository repository;

    @BeforeEach
    void setUpFixtures() {
        users = new UserFixtures(entityManager, transactionManager);
        products = new ProductFixtures(entityManager, transactionManager);
        orders = new OrderFixtures(entityManager, transactionManager);
        reviews = new ReviewFixtures(entityManager, transactionManager);
    }

    @Test
    void findByCheckoutUserIdAndId_shouldFetchOwnedOrderAndAssociations() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.DELIVERED);
        reviews.review(purchase, 5);
        Order order = repository
            .findByCheckoutUserIdAndId(purchase.userId(), purchase.orderId())
            .orElseThrow();

        assertThat(Hibernate.isInitialized(order.getCheckout())).isTrue();
        assertThat(Hibernate.isInitialized(order.getShop())).isTrue();
        assertThat(Hibernate.isInitialized(order.getOrderItems())).isTrue();

        OrderItem item = order.getOrderItems().getFirst();

        assertThat(Hibernate.isInitialized(item.getProductVariant())).isTrue();
        assertThat(Hibernate.isInitialized(item.getReview())).isTrue();
        assertThat(item.getReview()).isNotNull();
    }

    @Test
    void findByCheckoutUserIdAndId_shouldExcludeForeignOrder() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.DELIVERED);
        reviews.review(purchase, 5);

        assertThat(
            repository.findByCheckoutUserIdAndId(-1L, purchase.orderId()).isEmpty()
        ).isTrue();
    }

    @Test
    void findByCheckoutUserId_shouldSortNewestFirstThenLowestId() {
        Long user = users.user();
        ProductFixtures.Catalog catalog = products.catalog();
        OrderFixtures.Purchase first = orders.purchase(user, catalog, OrderStatus.PENDING);
        OrderFixtures.Purchase second = orders.purchase(user, catalog, OrderStatus.PENDING);
        orders.purchase(OrderStatus.PENDING);
        Instant sameTime = Instant.now().minus(1, ChronoUnit.DAYS);
        jdbc.update(
            "UPDATE orders SET placed_at=? WHERE checkout_id IN (?,?)",
            sameTime.atOffset(ZoneOffset.UTC),
            first.checkoutId(),
            second.checkoutId()
        );

        assertThat(
            repository
                .findByCheckoutUserId(user, pageable("placedAt"))
                .stream()
                .map(Order::getId)
                .toList()
        ).isEqualTo(List.of(first.orderId(), second.orderId()));
    }
}
