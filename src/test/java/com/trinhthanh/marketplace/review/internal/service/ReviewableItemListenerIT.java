package com.trinhthanh.marketplace.review.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.order.event.OrderCompletedEvent;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.TestClock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/** The {@code OrderCompletedEvent} listener, given the event directly (reviews ticket 01, NFR 8). */
@IntegrationTest
class ReviewableItemListenerIT {

    private final ApplicationEventPublisher publisher;
    private final TransactionTemplate tx;
    private final JdbcTemplate jdbc;
    private final TestClock clock;

    ReviewableItemListenerIT(
            ApplicationEventPublisher publisher, TransactionTemplate tx, JdbcTemplate jdbc, TestClock clock) {
        this.publisher = publisher;
        this.tx = tx;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /** Publishes inside a transaction, as {@code order} does, and waits until the listener has handled it. */
    private void deliver(OrderCompletedEvent event) {
        tx.executeWithoutResult(status -> publisher.publishEvent(event));
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .until(() -> IdentityDb.count(jdbc, "select count(*) from event_publication") == 0);
    }

    @Test
    @DisplayName("NFR 8: the same event twice records each Order item once, with the first window end")
    void sameEventTwiceRecordsOnce() {
        UUID item = UUID.randomUUID();
        OrderCompletedEvent event = new OrderCompletedEvent(
                UUID.randomUUID(),
                UUID.randomUUID(),
                List.of(new OrderCompletedEvent.ItemEvent(
                        UUID.randomUUID(), UUID.randomUUID(), 1, item, "Áo", List.of("S", "Red"), null)),
                UUID.randomUUID(),
                clock.instant());

        deliver(event);
        clock.advance(Duration.ofDays(1));
        deliver(event);

        assertThat(IdentityDb.count(jdbc, "select count(*) from reviewable_items where id = ?", item))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject(
                        "select window_ends_at - completed_at from reviewable_items where id = ?", String.class, item))
                .isEqualTo("30 days");
    }
}
