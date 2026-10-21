package com.example.demo.engagement.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.engagement.EngagementFixtures;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.shop.enums.ShopStatus;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;

class UserShopFollowStatisticsServiceIT extends ServiceIntegrationSupport {

    private EngagementFixtures engagement;

    private UserFixtures users;

    private ProductFixtures products;

    @Autowired
    UserShopFollowStatisticsService service;

    @BeforeEach
    void setUpFixtures() {
        engagement = new EngagementFixtures(entityManager, transactionManager);
        users = new UserFixtures(entityManager, transactionManager);
        products = new ProductFixtures(entityManager, transactionManager);
    }

    @Test
    void getShopFollowerCount_shouldIncludeClosedShopFollowers() {
        ProductFixtures.Catalog catalog = products.catalog();
        Long user = users.user();
        engagement.follow(user, catalog.shopId(), LocalDateTime.now());
        jdbc.update("UPDATE shops SET shop_status='CLOSED' WHERE id=?", catalog.shopId());

        assertThat(service.getShopFollowerCount(catalog.shopId())).isEqualTo(1);
    }

    @ParameterizedTest(name = "shop status={0} → active follows={1}")
    @CsvSource({ "ACTIVE, 1", "CLOSED, 0" })
    void getActiveShopFollowingCount_shouldExcludeClosedShops(ShopStatus status, int expected) {
        ProductFixtures.Catalog catalog = products.catalog();
        Long user = users.user();
        engagement.follow(user, catalog.shopId(), LocalDateTime.now());
        jdbc.update("UPDATE shops SET shop_status=? WHERE id=?", status.name(), catalog.shopId());

        assertThat(service.getActiveShopFollowingCount(user)).isEqualTo(expected);
    }

    @Test
    void isFollowing_shouldReturnTrue_whenUserFollowsShop() {
        ProductFixtures.Catalog catalog = products.catalog();
        Long user = users.user();
        engagement.follow(user, catalog.shopId(), LocalDateTime.now());

        assertThat(service.isFollowing(user, catalog.shopId())).isTrue();
    }
}
