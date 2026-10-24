package com.example.demo.fixture.shop;

import static com.example.demo.testdata.common.UniqueTestData.unique;

import com.example.demo.fixture.common.JpaFixtureSupport;
import com.example.demo.shop.entity.Shop;
import com.example.demo.shop.enums.ShopStatus;
import com.example.demo.user.entity.User;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.transaction.PlatformTransactionManager;

public final class ShopFixtures extends JpaFixtureSupport {

    public ShopFixtures(
        EntityManager entityManager,
        PlatformTransactionManager transactionManager
    ) {
        super(entityManager, transactionManager);
    }

    public Long shop(Long ownerId) {
        return persistFixture(() -> {
            Shop shop = new Shop();
            shop.setOwner(entityManager.getReference(User.class, ownerId));
            shop.setShopName(unique("shop_"));
            shop.setAddress("HCM");
            shop.setShopStatus(ShopStatus.ACTIVE);
            shop.setJoinDate(Instant.now().minus(2, ChronoUnit.DAYS));
            entityManager.persist(shop);
            return shop.getId();
        });
    }
}
