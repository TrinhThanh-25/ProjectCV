package com.trinhthanh.marketplace.storefront;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.review.event.ProductRatingChangedEvent;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.Snapshots;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/** The newest rating snapshot wins, whatever the delivery order or count (reviews ticket 05, NFR 8). */
@IntegrationTest
class RatingProjectionIT {

    private final ApplicationEventPublisher publisher;
    private final TransactionTemplate tx;
    private final JdbcTemplate jdbc;

    RatingProjectionIT(ApplicationEventPublisher publisher, TransactionTemplate tx, JdbcTemplate jdbc) {
        this.publisher = publisher;
        this.tx = tx;
        this.jdbc = jdbc;
    }

    private UUID productWithSnapshot() {
        UUID product = UUID.randomUUID();
        Snapshots.publish(publisher, tx, jdbc, Snapshots.product(product, UUID.randomUUID(), 0, "Áo", 1));
        return product;
    }

    private String stored(UUID product) {
        return jdbc.queryForList(
                        "select rating_sum || '/' || rating_count || '/' || rating || '/' || rating_version"
                                + " from storefront_products where id = ?",
                        String.class,
                        product)
                .getFirst();
    }

    @Test
    @DisplayName("NFR 8: an older rating snapshot delivered after a newer one changes nothing")
    void olderSnapshotIsIgnored() {
        UUID product = productWithSnapshot();

        Snapshots.publish(
                publisher,
                tx,
                jdbc,
                new ProductRatingChangedEvent(product, UUID.randomUUID(), 9, 2, 2),
                new ProductRatingChangedEvent(product, UUID.randomUUID(), 5, 1, 1));

        assertThat(stored(product)).isEqualTo("9/2/4.5/2");
    }

    @Test
    @DisplayName("NFR 8: the same rating snapshot delivered twice changes nothing the second time")
    void repeatedSnapshotChangesNothing() {
        UUID product = productWithSnapshot();

        // Review's first snapshot of a Product has version 0.
        Snapshots.publish(publisher, tx, jdbc, new ProductRatingChangedEvent(product, UUID.randomUUID(), 5, 1, 0));
        Snapshots.publish(publisher, tx, jdbc, new ProductRatingChangedEvent(product, UUID.randomUUID(), 4, 1, 0));

        assertThat(stored(product)).isEqualTo("5/1/5.0/0");
    }

    @Test
    @DisplayName("A later Product snapshot keeps the rating")
    void productSnapshotKeepsRating() {
        UUID product = productWithSnapshot();
        Snapshots.publish(publisher, tx, jdbc, new ProductRatingChangedEvent(product, UUID.randomUUID(), 5, 1, 1));

        Snapshots.publish(publisher, tx, jdbc, Snapshots.product(product, UUID.randomUUID(), 1, "Áo 2", 1));

        assertThat(stored(product)).isEqualTo("5/1/5.0/1");
        assertThat(jdbc.queryForList("select rating from storefront_products where id = ?", BigDecimal.class, product)
                        .getFirst())
                .isEqualByComparingTo("5.0");
    }
}
