package com.example.demo.engagement.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.demo.config.RepositoryIntegrationSupport;
import com.example.demo.engagement.entity.Review;
import com.example.demo.fixture.engagement.ReviewFixtures;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.media.entity.ImageUpload;
import com.example.demo.order.enums.OrderStatus;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

class ReviewVersionRepositoryIT extends RepositoryIntegrationSupport {
    @Autowired ReviewRepository repository;

    @Test
    void persist_shouldInitializeReviewVersion() {
        Long id = createReview();

        assertThat(repository.findById(id).orElseThrow().getVersion()).isZero();
    }

    @Test
    void saveAndFlush_shouldIncrementVersion_whenOnlyImagesChange() {
        Long id = createReview();
        Review review = repository.findById(id).orElseThrow();
        Long version = review.getVersion();
        Integer rating = review.getRating();
        String comment = review.getComment();
        review.getImages().clear();

        repository.saveAndFlush(review);
        entityManager.clear();
        Review saved = repository.findById(id).orElseThrow();
        assertThat(saved.getVersion()).isGreaterThan(version);
        assertThat(saved.getImages()).isEmpty();
        assertThat(saved.getRating()).isEqualTo(rating);
        assertThat(saved.getComment()).isEqualTo(comment);
    }

    @ParameterizedTest
    @ValueSource(strings = {"content", "images"})
    void saveAndFlush_shouldRejectStaleReviewSnapshot(String field) {
        Long id = createReview();
        Review stale = repository.findById(id).orElseThrow();
        // Keep detached image references initialized before another version is saved.
        List<ImageUpload> previousImages = new ArrayList<>(stale.getImages());
        entityManager.detach(stale);
        stale.setImages(previousImages);
        Review current = repository.findById(id).orElseThrow();
        if (field.equals("content")) {
            current.setComment("First update");
            stale.setComment("Stale update");
        } else {
            current.getImages().clear();
            stale.getImages().clear();
        }
        repository.saveAndFlush(current);
        entityManager.clear();

        assertThatThrownBy(() -> repository.saveAndFlush(stale))
            .isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }

    private Long createReview() {
        OrderFixtures.Purchase purchase = new OrderFixtures(entityManager, transactionManager)
            .purchase(OrderStatus.COMPLETED);
        Long id = new ReviewFixtures(entityManager, transactionManager).review(purchase, 4);
        flushAndClear();
        return id;
    }
}
