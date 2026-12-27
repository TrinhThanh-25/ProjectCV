package com.trinhthanh.marketplace.media.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.media.internal.integration.ImageStorage;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import java.sql.Timestamp;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

/** Catalog-stock audit phase 4: cleanup rules (MED-67/69/70/73/74), run by calling the job directly. */
@IntegrationTest
class PendingImageCleanupRulesIT {

    private final PendingImageCleanupService cleanup;
    private final JdbcTemplate jdbc;
    private final ImageStorage storage;

    PendingImageCleanupRulesIT(PendingImageCleanupService cleanup, JdbcTemplate jdbc, ImageStorage storage) {
        this.cleanup = cleanup;
        this.jdbc = jdbc;
        this.storage = storage;
    }

    private UUID insert(Duration age, boolean withRaw) {
        UUID id = UUID.randomUUID();
        UUID owner = UUID.randomUUID();
        Timestamp created = Timestamp.from(TestInfrastructure.NOW.minus(age));
        jdbc.update("""
                insert into images (id, owner_id, status, content_type, size_bytes, created_at, updated_at, version)
                values (?, ?, 'PENDING', 'image/png', 10, ?, ?, 0)
                """, id, owner, created, created);
        if (withRaw) {
            storage.write(ImageKeys.pending(owner, id), "image/png", new byte[] {1, 2, 3});
        }
        return id;
    }

    private boolean rowExists(UUID id) {
        return Objects.requireNonNull(
                        jdbc.queryForObject("select count(*) from images where id = ?", Integer.class, id))
                == 1;
    }

    @Test
    @DisplayName("MED-67: a PENDING Image exactly 24 h old is not older than 24 h, so it is kept")
    void exactlyAtTheBoundaryIsKept() {
        UUID id = insert(Duration.ofHours(24), true);
        cleanup.discardStale();
        assertThat(rowExists(id)).isTrue();
    }

    @Test
    @DisplayName("MED-69: a second run right after the first changes nothing")
    void repeatedRunChangesNothing() {
        UUID id = insert(Duration.ofHours(30), true);
        assertThat(cleanup.discardStale()).isPositive();
        assertThat(rowExists(id)).isFalse();
        assertThat(cleanup.discardStale()).isZero();
    }

    @Test
    @DisplayName("MED-70: two concurrent runs discard each row once and neither fails")
    void concurrentRuns() throws Exception {
        List<UUID> ids = List.of(
                insert(Duration.ofHours(30), true),
                insert(Duration.ofHours(30), true),
                insert(Duration.ofHours(30), true));
        List<Integer> discarded = RaceSupport.raceAll(List.of(cleanup::discardStale, cleanup::discardStale));
        assertThat(discarded.stream().mapToInt(Integer::intValue).sum()).isEqualTo(ids.size());
        assertThat(ids).noneMatch(this::rowExists);
    }

    @Test
    @DisplayName("MED-73: a stale row whose raw object is already gone is still removed without failing")
    void missingRawObject() {
        UUID id = insert(Duration.ofHours(30), false);
        cleanup.discardStale();
        assertThat(rowExists(id)).isFalse();
    }

    @Test
    @DisplayName("MED-74: an upload landing after the cleanup removed the row leaves no CONFIRMED row")
    void uploadAfterCleanup() {
        UUID id = UUID.randomUUID();
        UUID owner = UUID.randomUUID();
        storage.write(ImageKeys.pending(owner, id), "image/png", new byte[] {1, 2, 3});
        assertThat(jdbc.queryForObject("select count(*) from images where id = ?", Integer.class, id))
                .isZero();
        cleanup.discardStale();
        assertThat(jdbc.queryForObject(
                        "select count(*) from images where id = ? and status = 'CONFIRMED'", Integer.class, id))
                .isZero();
    }
}
