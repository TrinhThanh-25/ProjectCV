package com.trinhthanh.marketplace.media.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.media.internal.integration.ImageSize;
import com.trinhthanh.marketplace.media.internal.integration.ImageStorage;
import com.trinhthanh.marketplace.media.internal.integration.PresignedUpload;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.TestClock;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import java.lang.reflect.Method;
import java.sql.Timestamp;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;

/** The job that discards unconfirmed Images (media-upload issue 07, story 13), run by calling its method directly. */
@IntegrationTest
class PendingImageCleanupIT {

    /** Wraps the real storage so a test can make the delete of chosen objects fail, like an S3 outage would. */
    static final class FailingImageStorage implements ImageStorage {

        private final ImageStorage delegate;
        private final Set<String> failingDeletes = ConcurrentHashMap.newKeySet();

        FailingImageStorage(ImageStorage delegate) {
            this.delegate = delegate;
        }

        void failDeleteOf(String key) {
            failingDeletes.add(key);
        }

        void recover() {
            failingDeletes.clear();
        }

        @Override
        public PresignedUpload presignUpload(String key, String contentType, long sizeBytes, Duration validFor) {
            return delegate.presignUpload(key, contentType, sizeBytes, validFor);
        }

        @Override
        public OptionalLong sizeOf(String key) {
            return delegate.sizeOf(key);
        }

        @Override
        public Optional<byte[]> read(String key) {
            return delegate.read(key);
        }

        @Override
        public void write(String key, String contentType, byte[] bytes) {
            delegate.write(key, contentType, bytes);
        }

        @Override
        public void delete(String key) {
            if (failingDeletes.contains(key)) {
                throw new IllegalStateException("S3 is down");
            }
            delegate.delete(key);
        }
    }

    @TestConfiguration
    static class FailingStorageConfiguration {

        @Bean
        static BeanPostProcessor failingImageStorage() {
            return new BeanPostProcessor() {
                @Override
                public Object postProcessAfterInitialization(Object bean, String beanName) {
                    return bean instanceof ImageStorage storage ? new FailingImageStorage(storage) : bean;
                }
            };
        }
    }

    private final PendingImageCleanupService cleanup;
    private final JdbcTemplate jdbc;
    private final ImageStorage storage;
    private final TestClock clock;

    PendingImageCleanupIT(
            PendingImageCleanupService cleanup, JdbcTemplate jdbc, ImageStorage storage, TestClock clock) {
        this.cleanup = cleanup;
        this.jdbc = jdbc;
        this.storage = storage;
        this.clock = clock;
    }

    private UUID insert(String status, Duration age) {
        UUID id = UUID.randomUUID();
        UUID owner = UUID.randomUUID();
        Timestamp created = Timestamp.from(TestInfrastructure.NOW.minus(age));
        jdbc.update("""
                insert into media.images (id, owner_id, status, content_type, size_bytes, created_at, updated_at, version)
                values (?, ?, ?, 'image/png', 10, ?, ?, 0)
                """, id, owner, status, created, created);
        storage.write(ImageKeys.pending(owner, id), "image/png", new byte[] {1, 2, 3});
        return id;
    }

    private UUID ownerOf(UUID id) {
        return Objects.requireNonNull(
                jdbc.queryForObject("select owner_id from media.images where id = ?", UUID.class, id));
    }

    private boolean rowExists(UUID id) {
        return Objects.requireNonNull(
                        jdbc.queryForObject("select count(*) from media.images where id = ?", Integer.class, id))
                == 1;
    }

    private boolean rawExists(UUID id) {
        UUID owner = ownerOf(id);
        return storage.sizeOf(ImageKeys.pending(owner, id)).isPresent();
    }

    @Test
    @DisplayName("A PENDING Image 24 h 1 min old is gone, row and raw object")
    void staleIsDiscarded() {
        // given
        UUID id = insert("PENDING", Duration.ofHours(24).plusMinutes(1));
        UUID owner = ownerOf(id);

        // when
        cleanup.discardStale();

        // then
        assertThat(rowExists(id)).isFalse();
        assertThat(storage.sizeOf(ImageKeys.pending(owner, id))).isEmpty();
    }

    @Test
    @DisplayName("A PENDING Image 23 h old is untouched")
    void youngIsKept() {
        // given
        UUID id = insert("PENDING", Duration.ofHours(23));

        // when
        cleanup.discardStale();

        // then
        assertThat(rowExists(id)).isTrue();
        assertThat(rawExists(id)).isTrue();
    }

    @Test
    @DisplayName("The clock decides the age: a PENDING Image becomes stale when time moves on")
    void clockDecidesAge() {
        // given
        UUID id = insert("PENDING", Duration.ofHours(23));
        cleanup.discardStale();
        assertThat(rowExists(id)).isTrue();

        // when
        clock.advance(Duration.ofHours(1).plusMinutes(1));
        cleanup.discardStale();

        // then
        assertThat(rowExists(id)).isFalse();
    }

    @Test
    @DisplayName("A CONFIRMED Image older than 24 h is untouched, row and sizes")
    void confirmedIsNeverTouched() {
        // given
        UUID id = insert("CONFIRMED", Duration.ofDays(30));
        for (ImageSize size : ImageSize.values()) {
            storage.write(ImageKeys.image(id, size), "image/webp", new byte[] {1});
        }

        // when
        cleanup.discardStale();

        // then
        assertThat(rowExists(id)).isTrue();
        for (ImageSize size : ImageSize.values()) {
            assertThat(storage.sizeOf(ImageKeys.image(id, size))).isPresent();
        }
    }

    @Test
    @DisplayName("More Images than one batch are all removed in one run")
    void moreThanOneBatch() {
        // given
        int count = PendingImageCleanupService.BATCH_SIZE + 5;
        Timestamp created = Timestamp.from(TestInfrastructure.NOW.minus(Duration.ofHours(30)));
        UUID owner = UUID.randomUUID();
        jdbc.update("""
                insert into media.images (id, owner_id, status, content_type, size_bytes, created_at, updated_at, version)
                select gen_random_uuid(), ?, 'PENDING', 'image/png', 10, ?, ?, 0 from generate_series(1, ?)
                """, owner, created, created, count);

        // when
        int removed = cleanup.discardStale();

        // then
        assertThat(removed).isEqualTo(count);
        assertThat(jdbc.queryForObject("select count(*) from media.images where owner_id = ?", Integer.class, owner))
                .isZero();
    }

    @Test
    @DisplayName("A storage failure on one raw object does not stop the batch")
    void storageFailureDoesNotStopTheBatch() {
        // given two stale Images, and storage that fails to delete the first one's raw object
        UUID first = insert("PENDING", Duration.ofHours(30));
        UUID second = insert("PENDING", Duration.ofHours(30));
        FailingImageStorage failing = (FailingImageStorage) storage;
        String firstKey = ImageKeys.pending(ownerOf(first), first);
        failing.failDeleteOf(firstKey);

        // when
        int removed;
        try {
            removed = cleanup.discardStale();
        } finally {
            failing.recover();
        }

        // then both rows are gone and the second raw object is deleted; the first is left for the lifecycle rule
        assertThat(removed).isEqualTo(2);
        assertThat(rowExists(first)).isFalse();
        assertThat(rowExists(second)).isFalse();
        assertThat(storage.sizeOf(firstKey)).isPresent();
    }

    @Test
    @DisplayName("The job runs hourly under a ShedLock lock")
    void scheduledUnderShedLock() throws Exception {
        // when / then
        Method run = PendingImageCleanupService.class.getMethod("scheduledRun");
        assertThat(run.getAnnotation(Scheduled.class).cron()).isEqualTo("0 15 * * * *");
        assertThat(run.getAnnotation(SchedulerLock.class)).isNotNull();
    }
}
