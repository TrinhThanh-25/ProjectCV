package com.trinhthanh.marketplace.identity.internal.service.session;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Audit tests (auth-concurrency-audit): the cleanup job's batches on real PostgreSQL ({@code FOR UPDATE SKIP LOCKED}),
 * run by several workers at once, and against refresh. Covers CLN-02/03/11/12/18/19/20/22/23/25. Workers are threads in
 * one JVM on one database; two Spring contexts (ShedLock across instances) are BLOCKED_BY_TEST_INFRASTRUCTURE.
 */
@IntegrationTest
@AutoConfigureMockMvc
class SessionCleanupConcurrencyIT {

    private static final int EXPIRED = 1200; // more than two batches of 500

    private final SessionCleanupService cleanup;
    private final MockMvc mvc;
    private final IdentityDb db;
    private final JdbcTemplate jdbc;

    SessionCleanupConcurrencyIT(SessionCleanupService cleanup, MockMvc mvc, JdbcTemplate jdbc) {
        this.cleanup = cleanup;
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
    }

    private int count(String sql) {
        Integer n = jdbc.queryForObject(sql, Integer.class);
        return n == null ? 0 : n;
    }

    @Test
    @DisplayName(
            "CLN-02/11/19/23: four workers over more than one batch delete each eligible Session exactly once and spare the rest")
    void workersNeverDeleteTheSameRowTwice() throws Exception {
        // given 1200 expired Sessions, one active Session, one revoked yesterday (kept), one revoked 31 days ago
        String user = db.insertUser(AuthSupport.newEmail());
        for (int i = 0; i < EXPIRED; i++) {
            db.insertSession(user, TestInfrastructure.NOW.minusSeconds(60), null);
        }
        String active = db.insertSession(user, TestInfrastructure.NOW.plus(Duration.ofDays(5)), null);
        String recentlyRevoked = db.insertSession(
                user, TestInfrastructure.NOW.minusSeconds(60), TestInfrastructure.NOW.minus(Duration.ofDays(1)));
        String oldRevoked = db.insertSession(
                user,
                TestInfrastructure.NOW.plus(Duration.ofDays(5)),
                TestInfrastructure.NOW.minus(Duration.ofDays(31)));

        // when four workers run the job together
        List<Integer> deleted = RaceSupport.raceAll(4, cleanup::deleteUnusableSessions);

        // then the counts add up to the eligible rows: nothing was deleted twice or missed, and no orphan tokens remain
        assertThat(deleted.stream().mapToInt(Integer::intValue).sum()).isEqualTo(EXPIRED + 1);
        assertThat(db.sessionExists(active)).isTrue();
        assertThat(db.sessionExists(recentlyRevoked)).isTrue();
        assertThat(db.sessionExists(oldRevoked)).isFalse();
        assertThat(count("select count(*) from sessions")).isEqualTo(2);
        assertThat(count("select count(*) from refresh_tokens where session_id not in (select id from sessions)"))
                .isZero();
        assertThat(count("select count(*) from refresh_tokens")).isEqualTo(2);

        // and a later run is a no-op (CLN-01)
        assertThat(cleanup.deleteUnusableSessions()).isZero();
    }

    @Test
    @DisplayName("CLN-12/25: cleanup racing a refresh of an expired Session leaves no orphan tokens and no 5xx")
    void cleanupRacingRefreshOfAnExpiredSession() throws Exception {
        for (int round = 0; round < 10; round++) {
            // given a real Session that has expired
            String email = AuthSupport.newEmail();
            var tokens = AuthSupport.register(mvc, email, true);
            String sessionId = db.sessionIds(email).get(0);
            db.setSessionExpiry(sessionId, TestInfrastructure.NOW.minusSeconds(1));

            // when
            List<Object> results = new ArrayList<>(RaceSupport.raceAll(List.of(
                    () -> (Object) mvc.perform(AuthSupport.mobileRefresh(tokens.refreshToken()))
                            .andReturn()
                            .getResponse()
                            .getStatus(),
                    () -> (Object) cleanup.deleteUnusableSessions())));

            // then an expired Session is never refreshed, and its tokens went with it
            assertThat(results.get(0)).as("round %d", round).isEqualTo(401);
            assertThat(db.sessionExists(sessionId)).as("round %d", round).isFalse();
            assertThat(db.tokenCount(sessionId)).as("round %d", round).isZero();
        }
    }
}
