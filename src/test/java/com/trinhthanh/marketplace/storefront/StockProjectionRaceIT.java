package com.trinhthanh.marketplace.storefront;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.inventory.event.StockChangedEvent;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.Snapshots;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/** Many snapshots of one Variant's Stock delivered at once: the highest version stays. */
@IntegrationTest
class StockProjectionRaceIT {

    private final ApplicationEventPublisher publisher;
    private final TransactionTemplate tx;
    private final JdbcTemplate jdbc;

    StockProjectionRaceIT(ApplicationEventPublisher publisher, TransactionTemplate tx, JdbcTemplate jdbc) {
        this.publisher = publisher;
        this.tx = tx;
        this.jdbc = jdbc;
    }

    @Test
    @DisplayName("Eight versions raced leave version 8")
    void highestVersionWins() throws Exception {
        UUID variant = UUID.randomUUID();
        List<Callable<Boolean>> racers = new ArrayList<>();
        for (int version = 1; version <= 8; version++) {
            var snapshot = new StockChangedEvent(variant, version, version * 10);
            racers.add(() -> {
                tx.executeWithoutResult(status -> publisher.publishEvent(snapshot));
                return true;
            });
        }
        Collections.shuffle(racers);

        RaceSupport.raceAll(racers);
        Snapshots.awaitHandled(jdbc);

        assertThat(jdbc.queryForList(
                                "select available from storefront_stocks where variant_id = ?", Integer.class, variant)
                        .getFirst())
                .isEqualTo(80);
    }
}
