package com.example.demo.fixture.engagement;

import com.example.demo.catalog.entity.Product;
import com.example.demo.engagement.entity.UserShopFollow;
import com.example.demo.engagement.entity.Wishlist;
import com.example.demo.fixture.common.JpaFixtureSupport;
import com.example.demo.shop.entity.Shop;
import com.example.demo.user.entity.User;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import org.springframework.transaction.PlatformTransactionManager;

public final class EngagementFixtures extends JpaFixtureSupport {

    public EngagementFixtures(
        EntityManager entityManager,
        PlatformTransactionManager transactionManager
    ) {
        super(entityManager, transactionManager);
    }

    public Long follow(Long userId, Long shopId, LocalDateTime followedAt) {
        return persistFixture(() -> {
            UserShopFollow follow = new UserShopFollow();
            follow.setUser(entityManager.getReference(User.class, userId));
            follow.setShop(entityManager.getReference(Shop.class, shopId));
            follow.setFollowedAt(followedAt);
            entityManager.persist(follow);
            return follow.getId();
        });
    }

    public Long wishlist(Long userId, Long productId, LocalDateTime addedAt) {
        return persistFixture(() -> {
            Wishlist wishlist = new Wishlist();
            wishlist.setUser(entityManager.getReference(User.class, userId));
            wishlist.setProduct(entityManager.getReference(Product.class, productId));
            wishlist.setAddedAt(addedAt);
            entityManager.persist(wishlist);
            return wishlist.getId();
        });
    }
}
