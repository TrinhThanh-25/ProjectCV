package com.example.demo.order.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.config.RepositoryIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.order.enums.OrderStatus;
import java.util.List;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class OrderItemRepositoryIT extends RepositoryIntegrationSupport {

    private UserFixtures users;

    private ProductFixtures products;

    private OrderFixtures orders;

    @Autowired
    OrderItemRepository repository;

    @BeforeEach
    void setUpFixtures() {
        users = new UserFixtures(entityManager, transactionManager);
        products = new ProductFixtures(entityManager, transactionManager);
        orders = new OrderFixtures(entityManager, transactionManager);
    }

    @Test
    void findByOrderCheckoutUserIdAndOrderIdAndId_shouldFetchOwnedItemParents() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.COMPLETED);
        OrderItem item = repository
            .findByOrderCheckoutUserIdAndOrderIdAndId(
                purchase.userId(),
                purchase.orderId(),
                purchase.itemId()
            )
            .orElseThrow();

        assertThat(Hibernate.isInitialized(item.getOrder().getCheckout().getUser())).isTrue();
        assertThat(Hibernate.isInitialized(item.getProductVariant())).isTrue();
    }

    @Test
    void findByOrderCheckoutUserIdAndOrderIdAndId_shouldExcludeMismatchedOwner() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.COMPLETED);

        assertThat(
            repository
                .findByOrderCheckoutUserIdAndOrderIdAndId(
                    users.user(),
                    purchase.orderId(),
                    purchase.itemId()
                )
                .isEmpty()
        ).isTrue();
    }

    @Test
    void findByOrderCheckoutUserIdAndOrderIdAndId_shouldExcludeMismatchedOrder() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.COMPLETED);
        OrderFixtures.Purchase otherOrder = orders.purchase(
            purchase.userId(),
            purchase.catalog(),
            OrderStatus.COMPLETED
        );

        assertThat(
            repository.findByOrderCheckoutUserIdAndOrderIdAndId(
                purchase.userId(),
                otherOrder.orderId(),
                purchase.itemId()
            )
        ).isEmpty();
    }

    @Test
    void sumQuantitiesByProductIds_shouldCountOnlyMatchingOrderStatus() {
        ProductFixtures.Catalog catalog = products.catalog();
        Long user = users.user();
        orders.purchase(user, catalog, OrderStatus.COMPLETED);
        orders.purchase(user, catalog, OrderStatus.PENDING);

        assertThat(
            repository.sumQuantitiesByProductIds(
                List.of(catalog.productId()),
                OrderStatus.COMPLETED
            )
        ).singleElement().satisfies(count -> {
            assertThat(count.getId()).isEqualTo(catalog.productId());
            assertThat(count.getCount()).isEqualTo(2L);
        });
    }

    @Test
    void sumQuantitiesByProductIds_shouldReturnEmpty_whenProductHasNoOrders() {
        ProductFixtures.Catalog catalog = products.catalog();
        Long user = users.user();
        orders.purchase(user, catalog, OrderStatus.COMPLETED);
        orders.purchase(user, catalog, OrderStatus.PENDING);

        assertThat(
            repository.sumQuantitiesByProductIds(List.of(-1L), OrderStatus.COMPLETED)
        ).isEmpty();
    }
}
