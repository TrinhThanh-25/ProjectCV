package com.example.demo.engagement.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

import com.example.demo.config.RepositoryIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.engagement.EngagementFixtures;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.shop.entity.Shop;
import com.example.demo.shop.enums.ShopStatus;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class UserShopFollowRepositoryIT extends RepositoryIntegrationSupport {

    private EngagementFixtures engagement;

    private UserFixtures users;

    private ProductFixtures products;

    @Autowired
    UserShopFollowRepository repository;

    @BeforeEach
    void setUpFixtures() {
        engagement = new EngagementFixtures(entityManager, transactionManager);
        users = new UserFixtures(entityManager, transactionManager);
        products = new ProductFixtures(entityManager, transactionManager);
    }

    @Test
    void findFollowedShopsByUserId_shouldReturnOnlyActiveFollowedShops() {
        Long user = users.user();
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog second = products.catalog();
        engagement.follow(user, first.shopId(), LocalDateTime.now());
        engagement.follow(user, second.shopId(), LocalDateTime.now());
        jdbc.update("UPDATE shops SET shop_status='CLOSED' WHERE id=?", second.shopId());

        assertThat(
            repository
                .findFollowedShopsByUserId(user, ShopStatus.ACTIVE)
                .stream()
                .map(Shop::getId)
                .toList()
        ).isEqualTo(List.of(first.shopId()));
    }

    @Test
    void findByUserIdAndShopId_shouldExcludeForeignFollow() {
        Long user = users.user();
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog second = products.catalog();
        engagement.follow(user, first.shopId(), LocalDateTime.now());
        engagement.follow(user, second.shopId(), LocalDateTime.now());
        jdbc.update("UPDATE shops SET shop_status='CLOSED' WHERE id=?", second.shopId());

        assertThat(repository.findByUserIdAndShopId(-1L, first.shopId()).isEmpty()).isTrue();
    }

    @Test
    void findByUserIdAndShopId_shouldReturnOwnedFollow() {
        Long user = users.user();
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog second = products.catalog();
        engagement.follow(user, first.shopId(), LocalDateTime.now());
        engagement.follow(user, second.shopId(), LocalDateTime.now());
        jdbc.update("UPDATE shops SET shop_status='CLOSED' WHERE id=?", second.shopId());

        assertThat(repository.findByUserIdAndShopId(user, first.shopId()).isPresent()).isTrue();
    }

    @Test
    void countByShopId_shouldCountShopFollowers() {
        Long user = users.user();
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog second = products.catalog();
        engagement.follow(user, first.shopId(), LocalDateTime.now());
        engagement.follow(user, second.shopId(), LocalDateTime.now());
        jdbc.update("UPDATE shops SET shop_status='CLOSED' WHERE id=?", second.shopId());

        assertThat(repository.countByShopId(first.shopId())).isEqualTo(1);
    }

    @Test
    void countByUserIdAndShopShopStatus_shouldCountOnlyActiveFollows() {
        Long user = users.user();
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog second = products.catalog();
        engagement.follow(user, first.shopId(), LocalDateTime.now());
        engagement.follow(user, second.shopId(), LocalDateTime.now());
        jdbc.update("UPDATE shops SET shop_status='CLOSED' WHERE id=?", second.shopId());

        assertThat(repository.countByUserIdAndShopShopStatus(user, ShopStatus.ACTIVE)).isEqualTo(1);
    }

    @Test
    void existsByUserIdAndShopId_shouldFindOwnedFollow() {
        Long user = users.user();
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog second = products.catalog();
        engagement.follow(user, first.shopId(), LocalDateTime.now());
        engagement.follow(user, second.shopId(), LocalDateTime.now());
        jdbc.update("UPDATE shops SET shop_status='CLOSED' WHERE id=?", second.shopId());

        assertThat(repository.existsByUserIdAndShopId(user, first.shopId())).isTrue();
    }
}
