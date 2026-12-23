package com.trinhthanh.marketplace.storefront;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.engagement.event.FollowChangedEvent;
import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.shop.id.ShopId;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.Snapshots;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/** The newest Follow snapshot wins, whatever the delivery order or count (NFR 9, required test: event listener). */
@IntegrationTest
class FollowProjectionIT {

    private final ApplicationEventPublisher publisher;
    private final TransactionTemplate tx;
    private final JdbcTemplate jdbc;

    FollowProjectionIT(ApplicationEventPublisher publisher, TransactionTemplate tx, JdbcTemplate jdbc) {
        this.publisher = publisher;
        this.tx = tx;
        this.jdbc = jdbc;
    }

    private static FollowChangedEvent event(UserId user, ShopId shop, boolean following, long version) {
        return new FollowChangedEvent(user, shop, following, version);
    }

    private String rowOf(UserId user, ShopId shop) {
        return jdbc.queryForList(
                        "select following || ':' || version from storefront_shop_follows where user_id = ? and shop_id = ?",
                        String.class,
                        user.value(),
                        shop.value())
                .getFirst();
    }

    @Test
    @DisplayName("NFR 9: the same snapshot delivered twice changes nothing the second time")
    void repeatedSnapshotChangesNothing() {
        UserId user = new UserId(UUID.randomUUID());
        ShopId shop = new ShopId(UUID.randomUUID());

        Snapshots.publish(publisher, tx, jdbc, event(user, shop, true, 0));
        Snapshots.publish(publisher, tx, jdbc, event(user, shop, false, 0));

        assertThat(rowOf(user, shop)).isEqualTo("true:0");
    }

    @Test
    @DisplayName("NFR 9: an older snapshot delivered after a newer one changes nothing")
    void olderSnapshotIsIgnored() {
        UserId user = new UserId(UUID.randomUUID());
        ShopId shop = new ShopId(UUID.randomUUID());

        Snapshots.publish(publisher, tx, jdbc, event(user, shop, false, 3));
        Snapshots.publish(publisher, tx, jdbc, event(user, shop, true, 2));
        assertThat(rowOf(user, shop)).isEqualTo("false:3");

        Snapshots.publish(publisher, tx, jdbc, event(user, shop, true, 4));
        assertThat(rowOf(user, shop)).isEqualTo("true:4");
    }
}
