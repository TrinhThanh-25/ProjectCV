package com.trinhthanh.marketplace.storefront.internal.repository;

import com.trinhthanh.marketplace.inventory.event.StockChangedEvent;
import java.time.Instant;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Writes {@code storefront}'s copy of a Variant's available quantity. */
@Repository
public class StockProjectionRepository {

    private final JdbcClient jdbc;

    StockProjectionRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Inserts the quantity or replaces it, only if the snapshot is newer than the stored one (ADR-0029). False means stale or repeated. */
    public boolean upsert(StockChangedEvent event, Instant now) {
        return jdbc.sql("""
                        INSERT INTO storefront_stocks (variant_id, version, available, created_at, updated_at)
                        VALUES (:variantId, :version, :available, :now, :now)
                        ON CONFLICT (variant_id) DO UPDATE SET
                            version = EXCLUDED.version, available = EXCLUDED.available, updated_at = EXCLUDED.updated_at
                        WHERE storefront_stocks.version < EXCLUDED.version
                        """)
                        .param("variantId", event.variantId())
                        .param("version", event.version())
                        .param("available", event.available())
                        .param("now", ProductProjectionRepository.utc(now))
                        .update()
                == 1;
    }
}
