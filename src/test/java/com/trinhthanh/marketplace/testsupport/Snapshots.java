package com.trinhthanh.marketplace.testsupport;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.catalog.event.ProductChangedEvent;
import com.trinhthanh.marketplace.shared.money.Money;
import com.trinhthanh.marketplace.shop.event.ShopChangedEvent;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.awaitility.Awaitility;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/** Snapshot events built by hand and delivered the way {@code catalog} and {@code shop} deliver them. */
public final class Snapshots {

    private Snapshots() {}

    /**
     * An {@code ACTIVE} Product snapshot with one Option of {@code variants} values and a Variant on each, so the number
     * of child rows says which snapshot a row came from. The Slug depends on the ID only, as a real one never changes.
     */
    public static ProductChangedEvent product(UUID id, UUID shopId, long version, String name, int variants) {
        List<ProductChangedEvent.ValueEvent> values = IntStream.range(0, variants)
                .mapToObj(i -> new ProductChangedEvent.ValueEvent(UUID.randomUUID(), "v" + i))
                .toList();
        return new ProductChangedEvent(
                id,
                shopId,
                version,
                "ACTIVE",
                "slug-" + id,
                name,
                null,
                List.of(SeededCategories.LEAF),
                List.of(UUID.randomUUID()),
                TestInfrastructure.NOW,
                variants == 0
                        ? List.of()
                        : List.of(new ProductChangedEvent.OptionEvent(UUID.randomUUID(), "Size", values)),
                IntStream.range(0, variants)
                        .mapToObj(i -> new ProductChangedEvent.VariantEvent(
                                UUID.randomUUID(), List.of(values.get(i).id()), Money.vnd(1000L * (i + 1)), null))
                        .toList());
    }

    public static ShopChangedEvent shop(UUID id, long version, String name) {
        return new ShopChangedEvent(
                id,
                version,
                "shop-" + id,
                name,
                null,
                SellerSupport.ADDRESS,
                null,
                null,
                "ACTIVE",
                TestInfrastructure.NOW);
    }

    /** Publishes each event in its own committed transaction, so its listener runs, and waits until all are handled. */
    public static void publish(
            ApplicationEventPublisher publisher, TransactionTemplate tx, JdbcTemplate jdbc, Object... events) {
        for (Object event : events) {
            tx.executeWithoutResult(status -> publisher.publishEvent(event));
        }
        awaitHandled(jdbc);
    }

    /** Completed publications are deleted (architecture.md), so none left means every listener has finished. */
    public static void awaitHandled(JdbcTemplate jdbc) {
        Awaitility.await()
                .atMost(Duration.ofSeconds(10))
                .untilAsserted(
                        () -> assertThat(jdbc.queryForObject("select count(*) from event_publication", Integer.class))
                                .isZero());
    }
}
