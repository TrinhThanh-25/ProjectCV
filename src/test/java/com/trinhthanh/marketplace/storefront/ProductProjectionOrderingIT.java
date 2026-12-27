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

/** Delivery is at least once and unordered, so the newest Product snapshot wins (NFR 6). */
@IntegrationTest
class ProductProjectionOrderingIT {

    private final ApplicationEventPublisher publisher;
    private final TransactionTemplate tx;
    private final JdbcTemplate jdbc;

    ProductProjectionOrderingIT(ApplicationEventPublisher publisher, TransactionTemplate tx, JdbcTemplate jdbc) {
        this.publisher = publisher;
        this.tx = tx;
        this.jdbc = jdbc;
    }

    private String nameOf(UUID id) {
        return jdbc.queryForList("select name from storefront_products where id = ?", String.class, id)
                .getFirst();
    }

    private int count(String table, UUID id) {
        String column = table.equals("storefront_product_option_values")
                ? "option_id in (select id from storefront_product_options where product_id = ?)"
                : "product_id = ?";
        return jdbc.queryForList("select count(*) from " + table + " where " + column, Integer.class, id)
                .getFirst();
    }

    @Test
    @DisplayName("An older snapshot delivered after a newer one changes nothing, its child rows included")
    void olderSnapshotIsIgnored() {
        UUID id = UUID.randomUUID();
        UUID shop = UUID.randomUUID();

        Snapshots.publish(publisher, tx, jdbc, Snapshots.product(id, shop, 5, "Newest", 2));
        Snapshots.publish(publisher, tx, jdbc, Snapshots.product(id, shop, 3, "Older", 4));

        assertThat(nameOf(id)).isEqualTo("Newest");
        assertThat(count("storefront_variants", id)).isEqualTo(2);
        assertThat(count("storefront_product_option_values", id)).isEqualTo(2);
    }

    @Test
    @DisplayName("A newer snapshot replaces the child rows: a removed Option or Variant leaves none behind")
    void newerSnapshotReplacesChildRows() {
        UUID id = UUID.randomUUID();
        UUID shop = UUID.randomUUID();
        Snapshots.publish(publisher, tx, jdbc, Snapshots.product(id, shop, 1, "Before", 3));
        assertThat(count("storefront_variants", id)).isEqualTo(3);

        Snapshots.publish(publisher, tx, jdbc, Snapshots.product(id, shop, 2, "After", 0));

        assertThat(nameOf(id)).isEqualTo("After");
        assertThat(count("storefront_variants", id)).isZero();
        assertThat(count("storefront_product_options", id)).isZero();
        assertThat(count("storefront_product_option_values", id)).isZero();
    }

    @Test
    @DisplayName("The same snapshot delivered twice changes nothing the second time")
    void sameSnapshotTwiceChangesNothing() {
        UUID id = UUID.randomUUID();
        UUID shop = UUID.randomUUID();
        var first = Snapshots.product(id, shop, 4, "Once", 2);
        Snapshots.publish(publisher, tx, jdbc, first);
        // Same version, different content: only a repeat of the stored version could differ, and it must be ignored.
        Snapshots.publish(publisher, tx, jdbc, Snapshots.product(id, shop, 4, "Twice", 5));

        assertThat(nameOf(id)).isEqualTo("Once");
        assertThat(count("storefront_variants", id)).isEqualTo(2);
    }
}
