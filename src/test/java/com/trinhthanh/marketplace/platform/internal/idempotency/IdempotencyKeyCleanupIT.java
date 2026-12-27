package com.trinhthanh.marketplace.platform.internal.idempotency;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.TestClock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** The hourly cleanup of idempotency keys, run by calling its method directly (spec story 12). */
@IntegrationTest
class IdempotencyKeyCleanupIT {

    @Autowired
    IdempotencyKeyCleanup cleanup;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    TestClock clock;

    @Test
    @DisplayName("Deletes only the keys past their expiry, by the injected Clock")
    void deletesOnlyExpiredKeys() {
        UUID expired = UUID.randomUUID();
        UUID live = UUID.randomUUID();
        var base = java.time.OffsetDateTime.now(clock);
        insert(expired, base.minusMinutes(1));
        insert(live, base.plusHours(1));

        assertThat(cleanup.deleteExpired()).isEqualTo(1);

        List<@org.jspecify.annotations.Nullable UUID> left =
                jdbc.queryForList("select key from idempotency_keys", UUID.class);
        assertThat(left).containsExactly(live);

        clock.advance(Duration.ofHours(2));
        assertThat(cleanup.deleteExpired()).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from idempotency_keys", Integer.class))
                .isZero();
    }

    private void insert(UUID key, java.time.OffsetDateTime expiresAt) {
        jdbc.update(
                "insert into idempotency_keys (user_id, key, request_hash, expires_at, created_at)"
                        + " values (?, ?, 'h', ?, ?)",
                UUID.randomUUID(),
                key,
                expiresAt,
                expiresAt.minusHours(24));
    }
}
