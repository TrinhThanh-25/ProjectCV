package com.trinhthanh.marketplace.user.internal.service.session;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.TestClock;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import java.lang.reflect.Method;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;

/** The Session cleanup job (issue 07), with the fixed clock at NOW. */
@IntegrationTest
class SessionCleanupIT {

    private final SessionCleanupService cleanup;
    private final IdentityDb db;
    private final JdbcTemplate jdbc;
    private final TestClock clock;

    SessionCleanupIT(SessionCleanupService cleanup, JdbcTemplate jdbc, TestClock clock) {
        this.cleanup = cleanup;
        this.jdbc = jdbc;
        this.clock = clock;
        this.db = new IdentityDb(jdbc);
    }

    @Test
    @DisplayName("An expired Session is deleted, with its refresh tokens")
    void expiredSessionIsDeleted() {
        // given
        String user = db.insertUser(AuthSupport.newEmail());
        String expired = db.insertSession(user, TestInfrastructure.NOW.minusSeconds(1), null);
        assertThat(db.tokenCount(expired)).isEqualTo(1);

        // when
        cleanup.deleteUnusableSessions();

        // then
        assertThat(db.sessionExists(expired)).isFalse();
        assertThat(db.tokenCount(expired)).isZero();
    }

    @Test
    @DisplayName("A Session revoked 29 days ago is kept, and one revoked 31 days ago is deleted")
    void revokedSessionsAreKeptFor30Days() {
        // given
        String user = db.insertUser(AuthSupport.newEmail());
        String recent = db.insertSession(
                user,
                TestInfrastructure.NOW.plus(Duration.ofDays(5)),
                TestInfrastructure.NOW.minus(Duration.ofDays(29)));
        String old = db.insertSession(
                user,
                TestInfrastructure.NOW.plus(Duration.ofDays(5)),
                TestInfrastructure.NOW.minus(Duration.ofDays(31)));

        // when
        cleanup.deleteUnusableSessions();

        // then
        assertThat(db.sessionExists(recent)).isTrue();
        assertThat(db.tokenCount(recent)).isEqualTo(1);
        assertThat(db.sessionExists(old)).isFalse();
    }

    @Test
    @DisplayName("A Session revoked 10 days ago is kept even after its expiry has passed")
    void recentlyRevokedSessionIsKeptPastExpiry() {
        // given
        String user = db.insertUser(AuthSupport.newEmail());
        String revoked = db.insertSession(
                user,
                TestInfrastructure.NOW.minus(Duration.ofDays(1)),
                TestInfrastructure.NOW.minus(Duration.ofDays(10)));

        // when
        cleanup.deleteUnusableSessions();

        // then
        assertThat(db.sessionExists(revoked)).isTrue();
        assertThat(db.tokenCount(revoked)).isEqualTo(1);
    }

    @Test
    @DisplayName("An active Session is kept")
    void activeSessionIsKept() {
        // given
        String user = db.insertUser(AuthSupport.newEmail());
        String active = db.insertSession(user, TestInfrastructure.NOW.plus(Duration.ofDays(1)), null);

        // when
        cleanup.deleteUnusableSessions();

        // then
        assertThat(db.sessionExists(active)).isTrue();
    }

    @Test
    @DisplayName("A code and a token expired 25 hours ago are deleted")
    void codesAndTokensExpiredADayAgoAreDeleted() {
        // given
        String user = db.insertUser(AuthSupport.newEmail());
        insertCode(user, TestInfrastructure.NOW);
        insertToken(user, TestInfrastructure.NOW);
        clock.advance(Duration.ofHours(25));

        // when
        cleanup.deleteExpiredCodesAndTokens();

        // then
        assertThat(count("email_verification_codes", user)).isZero();
        assertThat(count("password_reset_tokens", user)).isZero();
    }

    @Test
    @DisplayName("A code and a token expired an hour ago are kept")
    void recentlyExpiredCodesAndTokensAreKept() {
        // given
        String user = db.insertUser(AuthSupport.newEmail());
        insertCode(user, TestInfrastructure.NOW);
        insertToken(user, TestInfrastructure.NOW);
        clock.advance(Duration.ofHours(1));

        // when
        cleanup.deleteExpiredCodesAndTokens();

        // then
        assertThat(count("email_verification_codes", user)).isEqualTo(1);
        assertThat(count("password_reset_tokens", user)).isEqualTo(1);
    }

    @Test
    @DisplayName("A valid code and a valid token are kept")
    void validCodesAndTokensAreKept() {
        // given
        String user = db.insertUser(AuthSupport.newEmail());
        insertCode(user, TestInfrastructure.NOW.plus(Duration.ofMinutes(5)));
        insertToken(user, TestInfrastructure.NOW.plus(Duration.ofMinutes(30)));

        // when
        cleanup.deleteExpiredCodesAndTokens();

        // then
        assertThat(count("email_verification_codes", user)).isEqualTo(1);
        assertThat(count("password_reset_tokens", user)).isEqualTo(1);
    }

    private void insertCode(String userId, Instant expiresAt) {
        jdbc.update(
                """
                insert into identity.email_verification_codes (id, user_id, code_hash, expires_at, created_at, updated_at)
                values (?::uuid, ?::uuid, 'h', ?, ?, ?)
                """,
                UUID.randomUUID().toString(),
                userId,
                Timestamp.from(expiresAt),
                Timestamp.from(TestInfrastructure.NOW),
                Timestamp.from(TestInfrastructure.NOW));
    }

    private void insertToken(String userId, Instant expiresAt) {
        jdbc.update(
                """
                insert into identity.password_reset_tokens (id, user_id, token_hash, expires_at, created_at, updated_at)
                values (?::uuid, ?::uuid, ?, ?, ?, ?)
                """,
                UUID.randomUUID().toString(),
                userId,
                UUID.randomUUID().toString(),
                Timestamp.from(expiresAt),
                Timestamp.from(TestInfrastructure.NOW),
                Timestamp.from(TestInfrastructure.NOW));
    }

    private int count(String table, String userId) {
        Integer n = jdbc.queryForObject(
                "select count(*) from identity." + table + " where user_id = ?::uuid", Integer.class, userId);
        return n == null ? 0 : n;
    }

    @Test
    @DisplayName("The job runs daily under a ShedLock lock")
    void runsDailyUnderALock() throws NoSuchMethodException {
        // given
        Method job = SessionCleanupService.class.getMethod("scheduledRun");

        // then
        assertThat(job.getAnnotation(Scheduled.class).cron()).isEqualTo("0 30 3 * * *");
        assertThat(job.getAnnotation(SchedulerLock.class).name()).isEqualTo("identity-session-cleanup");
    }
}
