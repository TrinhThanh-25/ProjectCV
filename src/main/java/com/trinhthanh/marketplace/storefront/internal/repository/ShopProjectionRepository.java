package com.trinhthanh.marketplace.storefront.internal.repository;

import com.trinhthanh.marketplace.shop.event.ShopChangedEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Writes {@code storefront}'s copy of a Shop. */
@Repository
public class ShopProjectionRepository {

    private final JdbcClient jdbc;

    ShopProjectionRepository(JdbcClient jdbc) {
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

    /** Inserts the Shop or replaces it, only if the snapshot is newer than the stored one (ADR-0029). False means stale or repeated. */
    public boolean upsert(ShopChangedEvent event, Instant now) {
        lockForUpsert(event.shopId());
        return jdbc.sql("""
                        INSERT INTO storefront_shops
                            (id, version, slug, name, description, address_line, logo_image_id, banner_image_id,
                             status, joined_at, created_at, updated_at)
                        VALUES (:id, :version, :slug, :name, :description, :addressLine, :logo, :banner,
                                :status, :joinedAt, :now, :now)
                        ON CONFLICT (id) DO UPDATE SET
                            version = EXCLUDED.version, slug = EXCLUDED.slug, name = EXCLUDED.name,
                            description = EXCLUDED.description, address_line = EXCLUDED.address_line,
                            logo_image_id = EXCLUDED.logo_image_id, banner_image_id = EXCLUDED.banner_image_id,
                            status = EXCLUDED.status, joined_at = EXCLUDED.joined_at, updated_at = EXCLUDED.updated_at
                        WHERE storefront_shops.version < EXCLUDED.version
                        """)
                        .param("id", event.shopId())
                        .param("version", event.version())
                        .param("slug", event.slug())
                        .param("name", event.name())
                        .param("description", event.description())
                        .param("addressLine", event.addressLine())
                        .param("logo", event.logoImageId())
                        .param("banner", event.bannerImageId())
                        .param("status", event.status())
                        .param("joinedAt", ProductProjectionRepository.utc(event.joinedAt()))
                        .param("now", ProductProjectionRepository.utc(now))
                        .update()
                == 1;
    }
}
