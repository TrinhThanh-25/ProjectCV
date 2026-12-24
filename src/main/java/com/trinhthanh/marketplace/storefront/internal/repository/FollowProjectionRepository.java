package com.trinhthanh.marketplace.storefront.internal.repository;

import com.trinhthanh.marketplace.engagement.event.FollowChangedEvent;
import java.time.Instant;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Writes {@code storefront}'s copy of a Follow. */
@Repository
public class FollowProjectionRepository {

    private final JdbcClient jdbc;

    FollowProjectionRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Inserts the Follow or replaces it, only if the snapshot is newer than the stored one (ADR-0029). False means stale or repeated. */
    public boolean upsert(FollowChangedEvent event, Instant now) {
        return jdbc.sql("""
                        INSERT INTO storefront_shop_follows (user_id, shop_id, version, following, created_at, updated_at)
                        VALUES (:userId, :shopId, :version, :following, :now, :now)
                        ON CONFLICT (user_id, shop_id) DO UPDATE SET
                            version = EXCLUDED.version, following = EXCLUDED.following, updated_at = EXCLUDED.updated_at
                        WHERE storefront_shop_follows.version < EXCLUDED.version
                        """)
                        .param("userId", event.userId().value())
                        .param("shopId", event.shopId().value())
                        .param("version", event.version())
                        .param("following", event.following())
                        .param("now", ProductProjectionRepository.utc(now))
                        .update()
                == 1;
    }
}
