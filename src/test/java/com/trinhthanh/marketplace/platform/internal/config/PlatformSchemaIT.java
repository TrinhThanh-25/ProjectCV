package com.trinhthanh.marketplace.platform.internal.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.sql.DataSource;
import net.javacrumbs.shedlock.core.LockConfiguration;
import net.javacrumbs.shedlock.core.SimpleLock;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import org.awaitility.Awaitility;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** The {@code platform} schema: the event publication registry and ShedLock, both with {@code timestamptz}. */
@IntegrationTest
@Import(PlatformSchemaIT.Listening.class)
class PlatformSchemaIT {

    record PingEvent(String id) {}

    @TestConfiguration(proxyBeanMethods = false)
    static class Listening {

        static final AtomicReference<String> RECEIVED = new AtomicReference<>();

        /** How many incomplete publications of the event the registry held while its listener ran. */
        static final AtomicInteger INCOMPLETE_WHILE_RUNNING = new AtomicInteger(-1);

        @Bean
        Listener pingListener(JdbcTemplate jdbc) {
            return new Listener(jdbc);
        }

        static class Listener {
            private final JdbcTemplate jdbc;

            Listener(JdbcTemplate jdbc) {
                this.jdbc = jdbc;
            }

            @ApplicationModuleListener
            void on(PingEvent event) {
                INCOMPLETE_WHILE_RUNNING.set(Objects.requireNonNull(jdbc.queryForObject(
                        "select count(*) from platform.event_publication"
                                + " where completion_date is null and serialized_event like ?",
                        Integer.class,
                        "%\"" + event.id() + "\"%")));
                RECEIVED.set(event.id());
            }
        }
    }

    private final JdbcTemplate jdbc;
    private final DataSource dataSource;
    private final ApplicationEventPublisher events;
    private final PlatformTransactionManager transactions;

    PlatformSchemaIT(
            JdbcTemplate jdbc,
            DataSource dataSource,
            ApplicationEventPublisher events,
            PlatformTransactionManager transactions) {
        this.jdbc = jdbc;
        this.dataSource = dataSource;
        this.events = events;
        this.transactions = transactions;
    }

    private List<@Nullable String> columnTypes(String table) {
        return jdbc.queryForList(
                "select column_name || ':' || data_type from information_schema.columns "
                        + "where table_schema = 'platform' and table_name = ? order by column_name",
                String.class,
                table);
    }

    @Test
    @DisplayName("Flyway created the event publication registry in the platform schema, with timestamptz columns")
    void eventPublicationTable() {
        // when / then
        assertThat(columnTypes("event_publication"))
                .contains(
                        "id:uuid",
                        "listener_id:text",
                        "serialized_event:text",
                        "publication_date:timestamp with time zone",
                        "completion_date:timestamp with time zone",
                        "last_resubmission_date:timestamp with time zone");
    }

    @Test
    @DisplayName("Flyway created the ShedLock table in the platform schema, with timestamptz columns")
    void shedlockTable() {
        // when / then
        assertThat(columnTypes("shedlock"))
                .containsExactly(
                        "lock_until:timestamp with time zone",
                        "locked_at:timestamp with time zone",
                        "locked_by:character varying",
                        "name:character varying");
    }

    @Test
    @DisplayName(
            "Platform migrations are recorded in the platform module's own Flyway history as applied and successful")
    void migrationsAreApplied() {
        // when
        // A module that migrates before platform leaves its own history table in public, so Flyway baselines the
        // platform history on a non-empty schema. That marker row is not a migration, so it is left out (error 0019).
        var descriptions = jdbc.queryForList(
                "select description from public.flyway_schema_history_platform"
                        + " where success and description <> '<< Flyway Baseline >>' order by installed_rank",
                String.class);

        // then
        assertThat(descriptions).containsExactly("create event publication", "create shedlock");
    }

    @Test
    @DisplayName("A published event is recorded in the registry while its listener runs, and deleted once it completes")
    void eventPublicationRegistryWorks() {
        // given
        new TransactionTemplate(transactions)
                .executeWithoutResult(status -> events.publishEvent(new PingEvent("ping-1")));

        // when / then
        Awaitility.await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            assertThat(Listening.RECEIVED.get()).isEqualTo("ping-1");
            assertThat(Listening.INCOMPLETE_WHILE_RUNNING.get()).isEqualTo(1);
            // completion-mode: delete (ADR-0026): a completed publication leaves no row behind
            Integer remaining = jdbc.queryForObject(
                    "select count(*) from platform.event_publication where serialized_event like ?",
                    Integer.class,
                    "%\"ping-1\"%");
            assertThat(remaining).isZero();
        });
    }

    @Test
    @DisplayName("ShedLock's JDBC provider locks against the platform timestamptz table, and releases the lock")
    void shedlockLocksAgainstTheTable() {
        // given
        JdbcTemplateLockProvider provider =
                new JdbcTemplateLockProvider(JdbcTemplateLockProvider.Configuration.builder()
                        .withJdbcTemplate(new JdbcTemplate(dataSource))
                        .withTableName("platform.shedlock")
                        .usingDbTime()
                        .build());
        LockConfiguration job =
                new LockConfiguration(TestInfrastructure.NOW, "nightly-job", Duration.ofMinutes(5), Duration.ZERO);

        // when
        Optional<SimpleLock> first = provider.lock(job);
        Optional<SimpleLock> whileHeld = provider.lock(job);

        // then
        assertThat(first).isPresent();
        assertThat(whileHeld).isEmpty();
        assertThat(jdbc.queryForObject(
                        "select pg_typeof(lock_until)::text from platform.shedlock where name = 'nightly-job'",
                        String.class))
                .isEqualTo("timestamp with time zone");

        first.orElseThrow().unlock();
        Optional<SimpleLock> afterRelease = provider.lock(job);
        assertThat(afterRelease).isPresent();
        afterRelease.orElseThrow().unlock();
    }
}
