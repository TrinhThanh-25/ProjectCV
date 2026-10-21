package com.example.demo.fixture.engagement;

import com.example.demo.engagement.entity.Review;
import com.example.demo.fixture.common.JpaFixtureSupport;
import com.example.demo.fixture.order.OrderFixtures.Purchase;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.user.entity.User;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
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
        return persistFixture(() -> {
            Review review = Review.builder()
                .user(entityManager.getReference(User.class, purchase.userId()))
                .orderItem(entityManager.getReference(OrderItem.class, purchase.itemId()))
                .rating(rating)
                .comment("Good")
                .createdAt(LocalDateTime.now().minusMinutes(1))
                .imageUrls(new ArrayList<>(List.of("https://example.test/review.png")))
                .build();
            entityManager.persist(review);
            return review.getId();
        });
    }
}
