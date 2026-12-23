package com.trinhthanh.marketplace.storefront;

import static org.assertj.core.api.Assertions.assertThat;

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

/** Many snapshots of one Product delivered at once: the highest version stays, with exactly its child rows. */
@IntegrationTest
class ProductProjectionRaceIT {

    private final ApplicationEventPublisher publisher;
    private final TransactionTemplate tx;
    private final JdbcTemplate jdbc;

    ProductProjectionRaceIT(ApplicationEventPublisher publisher, TransactionTemplate tx, JdbcTemplate jdbc) {
        this.publisher = publisher;
        this.tx = tx;
        this.jdbc = jdbc;
    }

    @Test
    @DisplayName("Eight versions raced leave version 8 and its eight Variants and values")
    void highestVersionWins() throws Exception {
        UUID id = UUID.randomUUID();
        UUID shop = UUID.randomUUID();
        List<Callable<Boolean>> racers = new ArrayList<>();
        for (int version = 1; version <= 8; version++) {
            var snapshot = Snapshots.product(id, shop, version, "v" + version, version);
            racers.add(() -> {
                tx.executeWithoutResult(status -> publisher.publishEvent(snapshot));
                return true;
            });
        }
        Collections.shuffle(racers);

        RaceSupport.raceAll(racers);
        Snapshots.awaitHandled(jdbc);

        assertThat(jdbc.queryForObject("select version from storefront_products where id = ?", Long.class, id))
                .isEqualTo(8L);
        assertThat(jdbc.queryForObject("select name from storefront_products where id = ?", String.class, id))
                .isEqualTo("v8");
        assertThat(jdbc.queryForObject(
                        "select count(*) from storefront_variants where product_id = ?", Integer.class, id))
                .isEqualTo(8);
        assertThat(jdbc.queryForObject(
                        "select count(*) from storefront_product_option_values v join storefront_product_options o on o.id = v.option_id where o.product_id = ?",
                        Integer.class,
                        id))
                .isEqualTo(8);
    }
}
