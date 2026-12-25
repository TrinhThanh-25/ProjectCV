package com.trinhthanh.marketplace.storefront.internal.repository;

import com.trinhthanh.marketplace.catalog.event.ProductChangedEvent;
import com.trinhthanh.marketplace.review.event.ProductRatingChangedEvent;
import com.trinhthanh.marketplace.shared.money.Money;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Writes {@code storefront}'s copy of a Product and its Options and Variants. */
@Repository
public class ProductProjectionRepository {

    private final JdbcClient jdbc;

    ProductProjectionRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Serialises snapshots of one row for the rest of the transaction. {@code ON CONFLICT (id)} only arbitrates the
     * ID: two first inserts of the same row can still collide on the unique slug and fail with a duplicate key.
     */
    private void lockForUpsert(UUID id) {
        jdbc.sql("SELECT pg_advisory_xact_lock(hashtextextended(?, 0))")
                .param(id.toString())
                .query()
                .rowSet();
    }

    /**
     * Inserts the Product or replaces it, only if the snapshot is newer than the stored one (ADR-0029). False means
     * stale or repeated: nothing changed. The row stays locked until the transaction ends, so a second snapshot of the
     * same Product waits and is then checked against this one.
     */
    public boolean upsert(ProductChangedEvent event, Instant now) {
        lockForUpsert(event.productId());
        List<Money> prices = event.variants().stream()
                .map(ProductChangedEvent.VariantEvent::price)
                .toList();
        Money min = prices.stream().min(Comparator.naturalOrder()).orElse(null);
        Money max = prices.stream().max(Comparator.naturalOrder()).orElse(null);
        return jdbc.sql("""
                        INSERT INTO storefront_products
                            (id, shop_id, version, status, slug, name, description, category_path, image_ids,
                             first_published_at, min_price, max_price, price_currency, created_at, updated_at)
                        VALUES (:id, :shopId, :version, :status, :slug, :name, :description, :categoryPath, :imageIds,
                                :firstPublishedAt, :minPrice, :maxPrice, :currency, :now, :now)
                        ON CONFLICT (id) DO UPDATE SET
                            shop_id = EXCLUDED.shop_id, version = EXCLUDED.version, status = EXCLUDED.status,
                            slug = EXCLUDED.slug, name = EXCLUDED.name, description = EXCLUDED.description,
                            category_path = EXCLUDED.category_path, image_ids = EXCLUDED.image_ids,
                            first_published_at = EXCLUDED.first_published_at, min_price = EXCLUDED.min_price,
                            max_price = EXCLUDED.max_price, price_currency = EXCLUDED.price_currency,
                            updated_at = EXCLUDED.updated_at
                        WHERE storefront_products.version < EXCLUDED.version
                        """)
                        .param("id", event.productId())
                        .param("shopId", event.shopId())
                        .param("version", event.version())
                        .param("status", event.status())
                        .param("slug", event.slug())
                        .param("name", event.name())
                        .param("description", event.description())
                        .param("categoryPath", event.categoryPath().toArray(UUID[]::new))
                        .param("imageIds", event.imageIds().toArray(UUID[]::new))
                        .param("firstPublishedAt", utcOrNull(event.firstPublishedAt()))
                        .param("minPrice", min == null ? null : min.amount())
                        .param("maxPrice", max == null ? null : max.amount())
                        .param("currency", min == null ? null : min.currency().getCurrencyCode())
                        .param("now", utc(now))
                        .update()
                == 1;
    }

    /**
     * Stores the rating totals only if the snapshot is newer than the stored one, in one statement (ADR-0029). False
     * means stale, repeated, or for a Product this module has not seen yet: nothing changed.
     */
    public boolean applyRating(ProductRatingChangedEvent event) {
        return jdbc.sql("""
                        UPDATE storefront_products
                        SET rating_sum = :sum, rating_count = :count,
                            rating = CASE WHEN :count > 0 THEN round(:sum::numeric / :count, 1) END,
                            rating_version = :version
                        WHERE id = :id AND rating_version < :version
                        """)
                        .param("sum", event.ratingSum())
                        .param("count", event.ratingCount())
                        .param("version", event.version())
                        .param("id", event.productId())
                        .update()
                == 1;
    }

    /** Replaces the Product's Option, Option value and Variant rows with the snapshot's. Call after {@link #upsert} applied. */
    public void replaceChildren(ProductChangedEvent event, Instant now) {
        UUID productId = event.productId();
        // The values go with their Options (ON DELETE CASCADE).
        jdbc.sql("DELETE FROM storefront_product_options WHERE product_id = ?")
                .param(productId)
                .update();
        jdbc.sql("DELETE FROM storefront_variants WHERE product_id = ?")
                .param(productId)
                .update();
        OffsetDateTime at = utc(now);
        List<ProductChangedEvent.OptionEvent> options = event.options();
        for (int i = 0; i < options.size(); i++) {
            ProductChangedEvent.OptionEvent option = options.get(i);
            jdbc.sql("""
                            INSERT INTO storefront_product_options (id, product_id, position, name, created_at, updated_at)
                            VALUES (?, ?, ?, ?, ?, ?)""")
                    .params(option.id(), productId, i, option.name(), at, at)
                    .update();
            List<ProductChangedEvent.ValueEvent> values = option.values();
            IntStream.range(0, values.size())
                    .forEach(j -> jdbc.sql("""
                                    INSERT INTO storefront_product_option_values
                                        (id, option_id, position, value, created_at, updated_at)
                                    VALUES (?, ?, ?, ?, ?, ?)""")
                            .params(
                                    values.get(j).id(),
                                    option.id(),
                                    j,
                                    values.get(j).value(),
                                    at,
                                    at)
                            .update());
        }
        List<ProductChangedEvent.VariantEvent> variants = event.variants();
        for (int i = 0; i < variants.size(); i++) {
            ProductChangedEvent.VariantEvent variant = variants.get(i);
            BigDecimal amount = variant.price().amount();
            jdbc.sql("""
                            INSERT INTO storefront_variants
                                (id, product_id, position, price_amount, price_currency, image_id, option_value_ids,
                                 created_at, updated_at)
                            VALUES (:id, :productId, :position, :amount, :currency, :imageId, :optionValueIds, :at, :at)""")
                    .param("id", variant.id())
                    .param("productId", productId)
                    .param("position", i)
                    .param("amount", amount)
                    .param("currency", variant.price().currency().getCurrencyCode())
                    .param("imageId", variant.imageId())
                    .param("optionValueIds", variant.optionValueIds().toArray(UUID[]::new))
                    .param("at", at)
                    .update();
        }
    }

    /** The JDBC driver takes an {@code OffsetDateTime}, not an {@code Instant}. */
    static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    static @Nullable OffsetDateTime utcOrNull(@Nullable Instant instant) {
        return instant == null ? null : utc(instant);
    }
}
