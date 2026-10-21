package com.example.demo.shop.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.engagement.EngagementFixtures;
import com.example.demo.fixture.engagement.ReviewFixtures;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.shop.dto.response.ShopResponse;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ShopServiceIT extends ServiceIntegrationSupport {

    private EngagementFixtures engagement;

    private UserFixtures users;

    private ProductFixtures products;

    private OrderFixtures orders;

    private ReviewFixtures reviews;

    @Autowired
    ShopService service;

    @BeforeEach
    void setUpFixtures() {
        engagement = new EngagementFixtures(entityManager, transactionManager);
        users = new UserFixtures(entityManager, transactionManager);
        products = new ProductFixtures(entityManager, transactionManager);
        orders = new OrderFixtures(entityManager, transactionManager);
        reviews = new ReviewFixtures(entityManager, transactionManager);
    }

    @Test
    void getShop_shouldIncludeCatalogReviewAndFollowStatistics() {
        ProductFixtures.Catalog catalog = products.catalog();
        Long user = users.user();
        engagement.follow(user, catalog.shopId(), LocalDateTime.now());
        reviews.review(orders.purchase(user, catalog, OrderStatus.DELIVERED), 4);
        ShopResponse shop = service.getShop(user, catalog.shopId());

        assertThat(shop.getFollowing()).isTrue();
        assertThat(shop.getFollowerCount()).isEqualTo(1L);
        assertThat(shop.getRating()).isEqualTo(4.0);
        assertThat(shop.getRatingCount()).isEqualTo(1L);
        assertThat(shop.getProductCount()).isEqualTo(1L);
    }

    @Test
    void getShop_shouldThrowNotFound_whenShopIsInactive() {
        ProductFixtures.Catalog catalog = products.catalog();
        jdbc.update("UPDATE shops SET shop_status='CLOSED' WHERE id=?", catalog.shopId());

        assertThrows(ResourceNotFoundException.class, () ->
            service.getShop(null, catalog.shopId())
        );
    }

    @Test
    void getOwnedShopEntity_shouldReturnOwnersShop() {
        ProductFixtures.Catalog catalog = products.catalog();
        Long user = users.user();
        engagement.follow(user, catalog.shopId(), LocalDateTime.now());
        reviews.review(orders.purchase(user, catalog, OrderStatus.DELIVERED), 4);

        assertThat(service.getOwnedShopEntity(catalog.ownerId()).orElseThrow().getId()).isEqualTo(
            catalog.shopId()
        );
    }
}
