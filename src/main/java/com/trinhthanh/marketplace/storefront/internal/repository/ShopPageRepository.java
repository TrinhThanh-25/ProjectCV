package com.trinhthanh.marketplace.storefront.internal.repository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Reads one Shop page from {@code storefront}'s own tables: one query. */
@Repository
public class ShopPageRepository {

    /** An {@code ACTIVE} Shop with the number of its {@code ACTIVE} Products. */
    public record ShopRow(
            UUID id,
            String slug,
            String name,
            @Nullable String description,
            String addressLine,
            @Nullable UUID logoImageId,
            @Nullable UUID bannerImageId,
            Instant joinedAt,
            long activeProductCount,
            long followerCount,
            @Nullable BigDecimal rating,
            long reviewCount) {}

    private final JdbcClient jdbc;

    ShopPageRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** The {@code ACTIVE} Shop with this Slug; the caller decides whether it has any active Product (CONTEXT.md: Shop). */
    public Optional<ShopRow> activeBySlug(String slug) {
        return jdbc.sql("""
                        SELECT s.id, s.slug, s.name, s.description, s.address_line, s.logo_image_id, s.banner_image_id,
                               s.joined_at,
                               (SELECT count(*) FROM storefront_products p
                                WHERE p.shop_id = s.id AND p.status = 'ACTIVE') AS active_product_count,
                               (SELECT count(*) FROM storefront_shop_follows f
                                WHERE f.shop_id = s.id AND f.following) AS follower_count,
                               (SELECT sum(p.rating_sum) FROM storefront_products p WHERE p.shop_id = s.id) AS rating_sum,
                               (SELECT sum(p.rating_count) FROM storefront_products p WHERE p.shop_id = s.id) AS rating_count
                        FROM storefront_shops s
                        WHERE s.slug = ? AND s.status = 'ACTIVE'
                        """)
                .param(slug)
                .query((rs, row) -> new ShopRow(
                        rs.getObject("id", UUID.class),
                        rs.getString("slug"),
                        rs.getString("name"),
                        rs.getString("description"),
                        rs.getString("address_line"),
                        rs.getObject("logo_image_id", UUID.class),
                        rs.getObject("banner_image_id", UUID.class),
                        rs.getObject("joined_at", java.time.OffsetDateTime.class)
                                .toInstant(),
                        rs.getLong("active_product_count"),
                        rs.getLong("follower_count"),
                        rs.getLong("rating_count") == 0
                                ? null
                                : BigDecimal.valueOf(rs.getLong("rating_sum"))
                                        .divide(
                                                BigDecimal.valueOf(rs.getLong("rating_count")),
                                                1,
                                                RoundingMode.HALF_UP),
                        rs.getLong("rating_count")))
                .optional();
    }
}
