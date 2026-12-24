package com.trinhthanh.marketplace.storefront;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.inventory.event.StockChangedEvent;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.Snapshots;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/** The newest Stock snapshot wins, whatever the delivery order or count (NFR 6). */
@IntegrationTest
class StockProjectionOrderingIT {

    private final ApplicationEventPublisher publisher;
    private final TransactionTemplate tx;
    private final JdbcTemplate jdbc;

    StockProjectionOrderingIT(ApplicationEventPublisher publisher, TransactionTemplate tx, JdbcTemplate jdbc) {
        this.publisher = publisher;
        this.tx = tx;
        this.jdbc = jdbc;
    }

    private int availableOf(UUID variantId) {
        return jdbc.queryForList(
                        "select available from storefront_stocks where variant_id = ?", Integer.class, variantId)
                .getFirst();
    }

    @Test
    @DisplayName("A Stock snapshot arriving before its Product's is kept")
    void stockArrivingFirstIsKept() {
        UUID variant = UUID.randomUUID();

        Snapshots.publish(publisher, tx, jdbc, new StockChangedEvent(variant, 0, 7));

        assertThat(availableOf(variant)).isEqualTo(7);
    }

    @Test
    @DisplayName("An older Stock snapshot delivered after a newer one changes nothing")
    void olderSnapshotIsIgnored() {
        UUID variant = UUID.randomUUID();

        Snapshots.publish(
                publisher, tx, jdbc, new StockChangedEvent(variant, 5, 50), new StockChangedEvent(variant, 3, 30));

        assertThat(availableOf(variant)).isEqualTo(50);
    }

    @Test
    @DisplayName("The same version delivered twice changes nothing the second time")
    void sameSnapshotTwiceChangesNothing() {
        UUID variant = UUID.randomUUID();

        // Listeners run asynchronously, so each delivery is awaited: "twice" means a second delivery after the first.
        Snapshots.publish(publisher, tx, jdbc, new StockChangedEvent(variant, 2, 20));
        Snapshots.publish(publisher, tx, jdbc, new StockChangedEvent(variant, 2, 99));

        assertThat(availableOf(variant)).isEqualTo(20);
    }
}
