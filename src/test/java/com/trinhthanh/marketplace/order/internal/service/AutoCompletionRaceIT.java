package com.trinhthanh.marketplace.order.internal.service;

import static com.trinhthanh.marketplace.testsupport.OrderSupport.confirmReceipt;
import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.order.event.OrderCompletedEvent;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.CartSupport.Listed;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.OrderSupport;
import com.trinhthanh.marketplace.testsupport.OrderSupport.Placed;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** The job against a Buyer's confirm receipt on one Order (ticket 08, NFR 8; contended write path). */
@IntegrationTest
@AutoConfigureMockMvc
@Import(AutoCompletionRaceIT.Collector.class)
class AutoCompletionRaceIT {

    /** Collects the events published on any thread, which {@code @RecordApplicationEvents} does not do. */
    @TestConfiguration
    static class Collector {
        static final List<OrderCompletedEvent> EVENTS = new CopyOnWriteArrayList<>();

        @EventListener
        void collect(OrderCompletedEvent event) {
            EVENTS.add(event);
        }
    }

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final OrderAutoCompletionJob job;

    AutoCompletionRaceIT(MockMvc mvc, JdbcTemplate jdbc, OrderAutoCompletionJob job) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.job = job;
    }

    @BeforeEach
    void clearEvents() {
        Collector.EVENTS.clear();
    }

    @Test
    @DisplayName("The job racing a Buyer's confirm receipt completes the Order once and publishes one event")
    void jobRacingConfirmReceiptCompletesOnce() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 5);
        Placed placed = OrderSupport.shipped(mvc, db, listed, 1);
        // Back-dating Shipping instead of advancing the clock keeps the Buyer's token valid.
        jdbc.update(
                "update orders set shipped_at = shipped_at - interval '8 days' where id = ?::uuid",
                placed.order().toString());
        int versionBefore = IdentityDb.count(
                jdbc,
                "select version from orders where id = ?::uuid",
                placed.order().toString());
        Callable<Object> receipt = () -> mvc.perform(confirmReceipt(placed.buyer(), placed.order()))
                .andReturn()
                .getResponse()
                .getStatus();
        Callable<Object> auto = job::run;

        RaceSupport.raceAll(List.of(receipt, auto, auto));

        assertThat(IdentityDb.count(
                        jdbc,
                        "select version from orders where id = ?::uuid and status = 'COMPLETED'",
                        placed.order().toString()))
                .isEqualTo(versionBefore + 1);
        assertThat(Collector.EVENTS.stream().filter(e -> e.orderId().equals(placed.order())))
                .hasSize(1);
    }
}
