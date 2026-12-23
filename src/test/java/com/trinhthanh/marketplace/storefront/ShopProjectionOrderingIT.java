package com.trinhthanh.marketplace.storefront;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.Snapshots;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/** The newest Shop snapshot wins, whatever the delivery order or count (NFR 6). */
@IntegrationTest
class ShopProjectionOrderingIT {

    private final ApplicationEventPublisher publisher;
    private final TransactionTemplate tx;
    private final JdbcTemplate jdbc;

    ShopProjectionOrderingIT(ApplicationEventPublisher publisher, TransactionTemplate tx, JdbcTemplate jdbc) {
        this.publisher = publisher;
        this.tx = tx;
        this.jdbc = jdbc;
    }

    private String nameOf(UUID id) {
        return jdbc.queryForList("select name from storefront_shops where id = ?", String.class, id)
                .getFirst();
    }

    @Test
    @DisplayName("An older Shop snapshot delivered after a newer one changes nothing")
    void olderSnapshotIsIgnored() {
        UUID id = UUID.randomUUID();

        Snapshots.publish(publisher, tx, jdbc, Snapshots.shop(id, 5, "Newest"));
        Snapshots.publish(publisher, tx, jdbc, Snapshots.shop(id, 3, "Older"));

        assertThat(nameOf(id)).isEqualTo("Newest");
    }

    @Test
    @DisplayName("The same version delivered twice changes nothing the second time")
    void sameSnapshotTwiceChangesNothing() {
        UUID id = UUID.randomUUID();

        Snapshots.publish(publisher, tx, jdbc, Snapshots.shop(id, 2, "Once"));
        Snapshots.publish(publisher, tx, jdbc, Snapshots.shop(id, 2, "Twice"));

        assertThat(nameOf(id)).isEqualTo("Once");
    }
}
