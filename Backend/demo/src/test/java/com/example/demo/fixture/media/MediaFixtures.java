package com.example.demo.fixture.media;

import com.example.demo.fixture.common.JpaFixtureSupport;
import com.example.demo.media.entity.MediaAsset;
import com.example.demo.user.entity.User;
import jakarta.persistence.EntityManager;
import org.springframework.transaction.PlatformTransactionManager;

public final class MediaFixtures extends JpaFixtureSupport {

    public MediaFixtures(
        EntityManager entityManager,
        PlatformTransactionManager transactionManager
    ) {
        super(entityManager, transactionManager);
    }

    public Long asset(Long userId) {
        return persistFixture(() -> {
            MediaAsset asset = new MediaAsset();
            asset.setUser(entityManager.getReference(User.class, userId));
            entityManager.persist(asset);
            return asset.getId();
        });
    }
}
