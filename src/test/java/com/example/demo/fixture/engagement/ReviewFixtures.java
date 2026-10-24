package com.example.demo.fixture.engagement;

import com.example.demo.engagement.entity.Review;
import com.example.demo.fixture.common.JpaFixtureSupport;
import com.example.demo.fixture.media.ImageUploadFixtures;
import com.example.demo.fixture.order.OrderFixtures.Purchase;
import com.example.demo.media.entity.ImageUpload;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.user.entity.User;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.springframework.transaction.PlatformTransactionManager;

public final class ReviewFixtures extends JpaFixtureSupport {

    public ReviewFixtures(
        EntityManager entityManager,
        PlatformTransactionManager transactionManager
    ) {
        super(entityManager, transactionManager);
    }

    public Long review(Purchase purchase, int rating) {
        Long imageId = new ImageUploadFixtures(entityManager, transactionManager).image(purchase.userId());
        return persistFixture(() -> {
            Review review = Review.builder()
                .user(entityManager.getReference(User.class, purchase.userId()))
                .orderItem(entityManager.getReference(OrderItem.class, purchase.itemId()))
                .rating(rating)
                .comment("Good")
                .createdAt(Instant.now().minus(1, ChronoUnit.MINUTES))
                .images(new ArrayList<>(List.of(entityManager.getReference(ImageUpload.class,
                    imageId))))
                .build();
            entityManager.persist(review);
            return review.getId();
        });
    }
}
