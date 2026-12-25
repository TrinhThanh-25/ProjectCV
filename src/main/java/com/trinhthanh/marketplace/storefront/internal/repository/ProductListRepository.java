package com.trinhthanh.marketplace.storefront.internal.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Reads a page of the Product list from {@code storefront}'s own tables: one query, whatever the page size. */
@Repository
public class ProductListRepository {

    /** A card, with the keys the cursor is made of. */
    public record CardRow(
            UUID id,
            Instant firstPublishedAt,
            String slug,
            String name,
            @Nullable UUID imageId,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            String currency,
            boolean inStock,
            UUID shopId,
            String shopSlug,
            String shopName,
            @Nullable BigDecimal rating,
            long reviewCount) {}

    /** The order of the list. */
    public enum Order {
        NEWEST,
        PRICE_ASC,
        PRICE_DESC,
        RATING_DESC
    }

    /**
     * What to read: the filters, the order and where to start. {@code afterKey} is the sort key of the last card of
     * the previous page (an ISO instant for {@code NEWEST}, a decimal otherwise) and {@code afterId} its ID.
     */
    public record Query(
            @Nullable UUID category,
            @Nullable BigDecimal minPrice,
            @Nullable BigDecimal maxPrice,
            @Nullable String shopSlug,
            boolean inStockOnly,
            Order order,
            @Nullable String afterKey,
            @Nullable UUID afterId,
            int limit) {}

    private final JdbcClient jdbc;

    ProductListRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Up to {@code limit} cards of {@code ACTIVE} Products of {@code ACTIVE} Shops after the cursor, in the sort's order. */
    public List<CardRow> page(Query filter) {
        StringBuilder sql = new StringBuilder("""
                SELECT p.id, p.first_published_at, p.slug, p.name, p.image_ids[1] AS image_id,
                       p.min_price, p.max_price, p.price_currency,
                       EXISTS (SELECT 1 FROM storefront_variants v
                               JOIN storefront_stocks st ON st.variant_id = v.id
                               WHERE v.product_id = p.id AND st.available > 0) AS in_stock,
                       s.id AS shop_id, s.slug AS shop_slug, s.name AS shop_name,
                       p.rating, p.rating_count
                FROM storefront_products p
                JOIN storefront_shops s ON s.id = p.shop_id
                WHERE p.status = 'ACTIVE' AND s.status = 'ACTIVE'
                """);
        List<Object> args = new ArrayList<>();
        if (filter.category() != null) {
            sql.append(" AND p.category_path @> ARRAY[?::uuid]\n");
            args.add(filter.category());
        }
        if (filter.minPrice() != null) {
            sql.append(" AND p.max_price >= ?\n");
            args.add(filter.minPrice());
        }
        if (filter.maxPrice() != null) {
            sql.append(" AND p.min_price <= ?\n");
            args.add(filter.maxPrice());
        }
        if (filter.shopSlug() != null) {
            sql.append(" AND s.slug = ?\n");
            args.add(filter.shopSlug());
        }
        if (filter.inStockOnly()) {
            sql.append("""
                     AND EXISTS (SELECT 1 FROM storefront_variants v
                                 JOIN storefront_stocks st ON st.variant_id = v.id
                                 WHERE v.product_id = p.id AND st.available > 0)
                    """);
        }
        Order sort = filter.order();
        String afterKey = filter.afterKey();
        if (afterKey != null) {
            if (sort == Order.NEWEST) {
                sql.append(" AND (p.first_published_at, p.id) < (?, ?)\n");
                args.add(OffsetDateTime.ofInstant(Instant.parse(afterKey), java.time.ZoneOffset.UTC));
            } else if (sort == Order.RATING_DESC) {
                // The key is "rating/time"; rating "-" is an unrated Product, which sorts after every rating.
                String[] key = afterKey.split("/", 2);
                OffsetDateTime at = OffsetDateTime.ofInstant(Instant.parse(key[1]), java.time.ZoneOffset.UTC);
                if (key[0].equals("-")) {
                    sql.append(" AND p.rating IS NULL AND (p.first_published_at, p.id) < (?, ?)\n");
                } else {
                    sql.append(
                            " AND (p.rating < ? OR p.rating IS NULL OR (p.rating = ? AND (p.first_published_at, p.id) < (?, ?)))\n");
                    BigDecimal rating = new BigDecimal(key[0]);
                    args.add(rating);
                    args.add(rating);
                }
                args.add(at);
            } else {
                sql.append(
                        sort == Order.PRICE_ASC
                                ? " AND (p.min_price, p.id) > (?, ?)\n"
                                : " AND (p.min_price, p.id) < (?, ?)\n");
                args.add(new BigDecimal(afterKey));
            }
            args.add(filter.afterId());
        }
        sql.append(
                switch (sort) {
                    case NEWEST -> " ORDER BY p.first_published_at DESC, p.id DESC";
                    case PRICE_ASC -> " ORDER BY p.min_price ASC, p.id ASC";
                    case PRICE_DESC -> " ORDER BY p.min_price DESC, p.id DESC";
                    case RATING_DESC -> " ORDER BY p.rating DESC NULLS LAST, p.first_published_at DESC, p.id DESC";
                });
        sql.append(" LIMIT ?");
        args.add(filter.limit());
        return jdbc.sql(sql.toString())
                .params(args)
                .query((rs, row) -> new CardRow(
                        rs.getObject("id", UUID.class),
                        rs.getObject("first_published_at", OffsetDateTime.class).toInstant(),
                        rs.getString("slug"),
                        rs.getString("name"),
                        rs.getObject("image_id", UUID.class),
                        rs.getBigDecimal("min_price"),
                        rs.getBigDecimal("max_price"),
                        rs.getString("price_currency"),
                        rs.getBoolean("in_stock"),
                        rs.getObject("shop_id", UUID.class),
                        rs.getString("shop_slug"),
                        rs.getString("shop_name"),
                        rs.getBigDecimal("rating"),
                        rs.getLong("rating_count")))
                .list();
    }
}
