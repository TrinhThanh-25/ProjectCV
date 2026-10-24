package com.example.demo.engagement.repository;

import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.config.RepositoryIntegrationSupport;
import com.example.demo.engagement.entity.UserShopFollow;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.engagement.EngagementFixtures;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.shop.entity.Shop;
import com.example.demo.shop.enums.ShopStatus;
import java.time.Instant;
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
    void findByUserIdAndShopShopStatus_shouldReturnOnlyActiveFollowedShops() {
        Long user = users.user();
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog second = products.catalog();
        engagement.follow(user, first.shopId(), Instant.now());
        engagement.follow(user, second.shopId(), Instant.now());
        jdbc.update("UPDATE shops SET shop_status='CLOSED' WHERE id=?", second.shopId());

        assertThat(
            repository
                .findByUserIdAndShopShopStatus(user, ShopStatus.ACTIVE, pageable())
                .stream()
                .map(UserShopFollow::getShop)
                .map(Shop::getId)
                .toList()
        ).isEqualTo(List.of(first.shopId()));
    }

    @Test
    void findByUserIdAndShopId_shouldExcludeForeignFollow() {
        Long user = users.user();
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog second = products.catalog();
        engagement.follow(user, first.shopId(), Instant.now());
        engagement.follow(user, second.shopId(), Instant.now());
        jdbc.update("UPDATE shops SET shop_status='CLOSED' WHERE id=?", second.shopId());

        assertThat(repository.findByUserIdAndShopId(-1L, first.shopId()).isEmpty()).isTrue();
    }

    @Test
    void findByUserIdAndShopId_shouldReturnOwnedFollow() {
        Long user = users.user();
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog second = products.catalog();
        engagement.follow(user, first.shopId(), Instant.now());
        engagement.follow(user, second.shopId(), Instant.now());
        jdbc.update("UPDATE shops SET shop_status='CLOSED' WHERE id=?", second.shopId());

        assertThat(repository.findByUserIdAndShopId(user, first.shopId()).isPresent()).isTrue();
    }

    @Test
    void countFollowersByShopIds_shouldCountShopFollowers() {
        Long user = users.user();
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog second = products.catalog();
        engagement.follow(user, first.shopId(), Instant.now());
        engagement.follow(user, second.shopId(), Instant.now());
        jdbc.update("UPDATE shops SET shop_status='CLOSED' WHERE id=?", second.shopId());

        assertThat(repository.countFollowersByShopIds(List.of(first.shopId())))
            .singleElement().satisfies(count -> {
                assertThat(count.getId()).isEqualTo(first.shopId());
                assertThat(count.getCount()).isEqualTo(1L);
            });
    }

    @Test
    void countByUserIdAndShopShopStatus_shouldCountOnlyActiveFollows() {
        Long user = users.user();
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog second = products.catalog();
        engagement.follow(user, first.shopId(), Instant.now());
        engagement.follow(user, second.shopId(), Instant.now());
        jdbc.update("UPDATE shops SET shop_status='CLOSED' WHERE id=?", second.shopId());

        assertThat(repository.countByUserIdAndShopShopStatus(user, ShopStatus.ACTIVE)).isEqualTo(1);
    }

    @Test
    void existsByUserIdAndShopId_shouldFindOwnedFollow() {
        Long user = users.user();
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog second = products.catalog();
        engagement.follow(user, first.shopId(), Instant.now());
        engagement.follow(user, second.shopId(), Instant.now());
        jdbc.update("UPDATE shops SET shop_status='CLOSED' WHERE id=?", second.shopId());

        assertThat(repository.existsByUserIdAndShopId(user, first.shopId())).isTrue();
    }
}
