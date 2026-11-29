package com.example.demo.engagement.service;

import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.common.exception.BusinessConflictException;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.engagement.dto.response.UserShopFollowResponse;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.user.UserFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class UserShopFollowServiceIT extends ServiceIntegrationSupport {

    private UserFixtures users;

    private ProductFixtures products;

    @Autowired
    UserShopFollowService service;

    @BeforeEach
    void setUpFixtures() {
        users = new UserFixtures(entityManager, transactionManager);
        products = new ProductFixtures(entityManager, transactionManager);
    }

    @Test
    void getFollowedShops_shouldListFollowedShop() {
        Long user = users.user();
        ProductFixtures.Catalog catalog = products.catalog();
        service.followShop(user, catalog.shopId());

        assertThat(service.getFollowedShops(user, pageable()).content()).hasSize(1);
    }

    @Test
    void followShop_shouldPersistShopAndTimestamp() {
        Long user = users.user();
        ProductFixtures.Catalog catalog = products.catalog();
        UserShopFollowResponse follow = service.followShop(user, catalog.shopId());

        assertThat(follow.getShopId()).isEqualTo(catalog.shopId());
        assertThat(follow.getFollowedAt()).isNotNull();
    }

    @Test
    void followShop_shouldPreserveExistingFollow() {
        Long user = users.user();
        ProductFixtures.Catalog catalog = products.catalog();
        service.followShop(user, catalog.shopId());

        service.followShop(user, catalog.shopId());
        assertThat(service.getFollowedShops(user, pageable()).totalElements()).isEqualTo(1);
    }

    @Test
    void unfollowShop_shouldRemoveExistingFollow() {
        Long user = users.user();
        ProductFixtures.Catalog catalog = products.catalog();
        service.followShop(user, catalog.shopId());
        service.unfollowShop(user, catalog.shopId());

        assertThat(service.getFollowedShops(user, pageable()).content()).isEmpty();
    }

    @Test
    void unfollowShop_shouldIgnoreAlreadyRemovedFollow() {
        Long user = users.user();
        ProductFixtures.Catalog catalog = products.catalog();
        service.followShop(user, catalog.shopId());
        service.unfollowShop(user, catalog.shopId());

        service.unfollowShop(user, catalog.shopId());
        assertThat(service.getFollowedShops(user, pageable()).content()).isEmpty();
    }
}
