package com.example.demo.engagement.repository;

import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.config.RepositoryIntegrationSupport;
import com.example.demo.engagement.entity.Wishlist;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.engagement.EngagementFixtures;
import com.example.demo.fixture.user.UserFixtures;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class WishlistRepositoryIT extends RepositoryIntegrationSupport {

    private EngagementFixtures engagement;

    private UserFixtures users;

    private ProductFixtures products;

    @Autowired
    WishlistRepository repository;

    @BeforeEach
    void setUpFixtures() {
        engagement = new EngagementFixtures(entityManager, transactionManager);
        users = new UserFixtures(entityManager, transactionManager);
        products = new ProductFixtures(entityManager, transactionManager);
    }

    @Test
    void findByUserId_shouldSortOwnedWishlistAndFetchProducts() {
        Long user = users.user();
        ProductFixtures.Catalog older = products.catalog();
        ProductFixtures.Catalog newer = products.catalog();
        Long first = engagement.wishlist(user, older.productId(), Instant.now().minus(1, ChronoUnit.DAYS));
        Long second = engagement.wishlist(
            user,
            newer.productId(),
            Instant.now().minus(1, ChronoUnit.HOURS)
        );
        List<Wishlist> entries = repository.findByUserId(user, pageable("addedAt")).getContent();

        assertThat(entries.stream().map(Wishlist::getId).toList()).isEqualTo(
            List.of(second, first)
        );
        assertThat(
            Hibernate.isInitialized(entries.getFirst().getProduct())
        ).isTrue();
    }

    @Test
    void findByUserIdAndProductId_shouldExcludeForeignWishlistEntry() {
        Long user = users.user();
        ProductFixtures.Catalog older = products.catalog();
        ProductFixtures.Catalog newer = products.catalog();
        Long first = engagement.wishlist(user, older.productId(), Instant.now().minus(1, ChronoUnit.DAYS));
        Long second = engagement.wishlist(
            user,
            newer.productId(),
            Instant.now().minus(1, ChronoUnit.HOURS)
        );

        assertThat(repository.findByUserIdAndProductId(-1L, newer.productId()).isEmpty()).isTrue();
    }

    @Test
    void findByUserIdAndProductId_shouldReturnOwnedWishlistEntry() {
        Long user = users.user();
        ProductFixtures.Catalog older = products.catalog();
        ProductFixtures.Catalog newer = products.catalog();
        Long first = engagement.wishlist(user, older.productId(), Instant.now().minus(1, ChronoUnit.DAYS));
        Long second = engagement.wishlist(
            user,
            newer.productId(),
            Instant.now().minus(1, ChronoUnit.HOURS)
        );

        assertThat(
            repository.findByUserIdAndProductId(user, newer.productId()).orElseThrow().getId()
        ).isEqualTo(second);
    }
}
