package com.example.demo.fixture.media;

import static com.example.demo.testdata.common.UniqueTestData.unique;

import com.example.demo.fixture.common.JpaFixtureSupport;
import com.example.demo.media.entity.ImageUpload;
import com.example.demo.media.enums.ImageUploadStatus;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.transaction.PlatformTransactionManager;

public final class ImageUploadFixtures extends JpaFixtureSupport {

    public ImageUploadFixtures(EntityManager entityManager, PlatformTransactionManager transactionManager) {
        super(entityManager, transactionManager);
    }

    public Long image() {
        return image(1L);
    }

    public Long image(Long userId) {
        return persistFixture(() -> {
            ImageUpload image = ImageUpload.builder()
                .stagingKey(unique("staging/users/" + userId + "/") + ".png")
                .finalKey(unique("images/") + ".png")
                .contentType("image/png")
                .status(ImageUploadStatus.COMPLETED.name())
                .expiresAt(Instant.now().plus(1, ChronoUnit.DAYS))
                .createdAt(Instant.now())
                .build();
            entityManager.persist(image);
            return image.getId();
        });
    }
}
