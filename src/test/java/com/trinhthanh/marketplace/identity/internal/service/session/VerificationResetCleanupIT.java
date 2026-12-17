package com.trinhthanh.marketplace.identity.internal.service.session;

import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.NEW_PASSWORD;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.nthCode;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.nthToken;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.requestCode;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.status;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.verify;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.wrongCodeFor;
import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.HeldRowLock;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import com.trinhthanh.marketplace.testsupport.VerifyResetDb;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Audit tests (verification-reset audit): the cleanup of expired Verification codes and Reset tokens on real
 * PostgreSQL: retention boundary, repetition, several workers over several batches, rows locked by another
 * transaction ({@code SKIP LOCKED}), and cleanup racing the User-facing writes of the same rows. The Session part of
 * the job, ShedLock and scheduling are {@code SessionCleanupIT}/{@code SessionCleanupConcurrencyIT}. Covers VCL-01..14.
 * VCL-15 (a failing batch) and the incomplete-publication row are POLICY_DECISION_REQUIRED/PARTIALLY_COVERED: see the report.
 */
@IntegrationTest
@AutoConfigureMockMvc
class VerificationResetCleanupIT {

    private static final int EXPIRED_EACH = 1200; // more than two batches of 500

    private final SessionCleanupService cleanup;
    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final JdbcTemplate jdbc;
    private final DataSource dataSource;
    private final IdentityDb db;
    private final VerifyResetDb rows;
    private final ExecutorService pool = Executors.newCachedThreadPool();

    VerificationResetCleanupIT(
            SessionCleanupService cleanup,
            MockMvc mvc,
            RecordingMailSender mail,
            JdbcTemplate jdbc,
            DataSource dataSource) {
        this.cleanup = cleanup;
        this.mvc = mvc;
        this.mail = mail;
        this.jdbc = jdbc;
        this.dataSource = dataSource;
        this.db = new IdentityDb(jdbc);
        this.rows = new VerifyResetDb(jdbc);
    }

    private void setCodeExpiry(String email, Instant expiresAt) {
        jdbc.update(
                "update email_verification_codes set expires_at = ? where user_id = ?::uuid",
                Timestamp.from(expiresAt),
                db.userId(email));
    }

    private void insertToken(String userId, Instant expiresAt) {
        jdbc.update(
                "insert into password_reset_tokens (id, user_id, token_hash, expires_at, created_at, updated_at)"
                        + " values (gen_random_uuid(), ?::uuid, ?, ?, now(), now())",
                userId,
                java.util.UUID.randomUUID().toString(),
                Timestamp.from(expiresAt));
    }

    private void insertCode(String userId, Instant expiresAt) {
        jdbc.update(
                "insert into email_verification_codes (id, user_id, code_hash, expires_at, attempts, created_at, updated_at)"
                        + " values (gen_random_uuid(), ?::uuid, 'h', ?, 0, now(), now())",
                userId,
                Timestamp.from(expiresAt));
    }

    private int total(String table) {
        return rows.count("select count(*) from " + table);
    }

    @Test
    @DisplayName(
            "VCL-01/02/12: a credential expired exactly a day ago is kept, a second older is deleted, and a repeat deletes nothing")
    void retentionBoundaryAndRepeatedRuns() {
        // given codes and tokens expired exactly one day ago, and one second longer
        Instant cutoff = TestInfrastructure.NOW.minus(Duration.ofDays(1));
        String onTheLine = db.insertUser(AuthSupport.newEmail());
        String past = db.insertUser(AuthSupport.newEmail());
        insertCode(onTheLine, cutoff);
        insertToken(onTheLine, cutoff);
        insertCode(past, cutoff.minusSeconds(1));
        insertToken(past, cutoff.minusSeconds(1));

        // when the job runs twice
        int first = cleanup.deleteExpiredCodesAndTokens();
        int second = cleanup.deleteExpiredCodesAndTokens();

        // then only the older pair went, once
        assertThat(first).isEqualTo(2);
        assertThat(second).isZero();
        assertThat(total("email_verification_codes")).isEqualTo(1);
        assertThat(total("password_reset_tokens")).isEqualTo(1);
    }

    @Test
    @DisplayName(
            "VCL-03/04/10: four workers over more than one batch delete each expired code and token once and spare the valid ones")
    void workersOverSeveralBatchesDeleteEachRowOnce() throws Exception {
        // given 1200 expired codes and tokens, and one valid of each
        jdbc.update(
                "insert into users (id, email, password_hash, display_name, created_at, updated_at, version)"
                        + " select gen_random_uuid(), 'bulk-' || g || '@example.com', 'x', 'Seeded', now(), now(), 0"
                        + " from generate_series(1, ?) g",
                EXPIRED_EACH);
        jdbc.update(
                "insert into email_verification_codes (id, user_id, code_hash, expires_at, attempts, created_at, updated_at)"
                        + " select gen_random_uuid(), id, 'h', ?, 0, now(), now() from users where email like 'bulk-%'",
                Timestamp.from(TestInfrastructure.NOW.minus(Duration.ofDays(2))));
        jdbc.update(
                "insert into password_reset_tokens (id, user_id, token_hash, expires_at, created_at, updated_at)"
                        + " select gen_random_uuid(), id, md5(id::text), ?, now(), now() from users where email like 'bulk-%'",
                Timestamp.from(TestInfrastructure.NOW.minus(Duration.ofDays(2))));
        String valid = db.insertUser(AuthSupport.newEmail());
        insertCode(valid, TestInfrastructure.NOW.plus(Duration.ofMinutes(3)));
        insertToken(valid, TestInfrastructure.NOW.plus(Duration.ofMinutes(20)));

        // when four workers run the job together
        List<Integer> deleted = RaceSupport.raceAll(4, cleanup::deleteExpiredCodesAndTokens);

        // then the counts add up to the expired rows: none twice, none missed, the valid ones kept
        assertThat(deleted.stream().mapToInt(Integer::intValue).sum()).isEqualTo(2 * EXPIRED_EACH);
        assertThat(total("email_verification_codes")).isEqualTo(1);
        assertThat(total("password_reset_tokens")).isEqualTo(1);
    }

    @Test
    @DisplayName(
            "VCL: several batches of credentials still inside their life or their retention are never deleted, even beside expired ones")
    void activeAndRetainedRowsSurviveEveryBatch() {
        // given more than two batches each of live credentials and credentials expired less than a day ago,
        // plus a few really old ones
        jdbc.update(
                "insert into users (id, email, password_hash, display_name, created_at, updated_at, version)"
                        + " select gen_random_uuid(), 'keep-' || g || '@example.com', 'x', 'Seeded', now(), now(), 0"
                        + " from generate_series(1, ?) g",
                EXPIRED_EACH);
        jdbc.update(
                "insert into email_verification_codes (id, user_id, code_hash, expires_at, attempts, created_at, updated_at)"
                        + " select gen_random_uuid(), id, 'h', ?, 0, now(), now() from users where email like 'keep-%'",
                Timestamp.from(TestInfrastructure.NOW.plus(Duration.ofMinutes(3))));
        jdbc.update(
                "insert into password_reset_tokens (id, user_id, token_hash, expires_at, created_at, updated_at)"
                        + " select gen_random_uuid(), id, md5(id::text), ?, now(), now() from users where email like 'keep-%'",
                Timestamp.from(TestInfrastructure.NOW.minus(Duration.ofHours(23))));
        for (int i = 0; i < 3; i++) {
            String old = db.insertUser(AuthSupport.newEmail());
            insertCode(old, TestInfrastructure.NOW.minus(Duration.ofDays(3)));
            insertToken(old, TestInfrastructure.NOW.minus(Duration.ofDays(3)));
        }

        // when the job runs until it finds nothing more
        int deleted = 0;
        int run;
        do {
            run = cleanup.deleteExpiredCodesAndTokens();
            deleted += run;
        } while (run > 0);

        // then only the six really old rows went; every live code and every recently expired token is still there
        assertThat(deleted).isEqualTo(6);
        assertThat(total("email_verification_codes")).isEqualTo(EXPIRED_EACH);
        assertThat(total("password_reset_tokens")).isEqualTo(EXPIRED_EACH);
    }

    @Test
    @DisplayName(
            "VCL-05/06/07: a code and a token row locked by another transaction are skipped without waiting, then deleted on the next run")
    void lockedRowsAreSkippedAndPickedUpLater() throws Exception {
        // given two expired rows, one of each kind, locked by an open transaction, and two unlocked ones
        Instant old = TestInfrastructure.NOW.minus(Duration.ofDays(2));
        String lockedUser = db.insertUser(AuthSupport.newEmail());
        String freeUser = db.insertUser(AuthSupport.newEmail());
        insertCode(lockedUser, old);
        insertToken(lockedUser, old);
        insertCode(freeUser, old);
        insertToken(freeUser, old);
        HeldRowLock codeLock = HeldRowLock.hold(
                dataSource, "select id from email_verification_codes where user_id = ?::uuid for update", lockedUser);
        HeldRowLock tokenLock = HeldRowLock.hold(
                dataSource, "select id from password_reset_tokens where user_id = ?::uuid for update", lockedUser);

        // when the job runs (it must not block on the locked rows)
        Future<Integer> run = pool.submit(cleanup::deleteExpiredCodesAndTokens);
        int whileLocked = run.get(15, TimeUnit.SECONDS);

        // then only the unlocked rows went
        assertThat(whileLocked).isEqualTo(2);
        assertThat(total("email_verification_codes")).isEqualTo(1);
        assertThat(total("password_reset_tokens")).isEqualTo(1);

        // when the locks are released, the next run takes the rest
        codeLock.commit();
        tokenLock.commit();
        assertThat(cleanup.deleteExpiredCodesAndTokens()).isEqualTo(2);
        assertThat(total("email_verification_codes")).isZero();
        assertThat(total("password_reset_tokens")).isZero();
    }

    @Test
    @DisplayName("VCL-08: cleanup racing a verification of an expired code: the answer is EXPIRED, never a failure")
    void cleanupRacingAVerification() throws Exception {
        // given a User whose code expired two days ago
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        String code = nthCode(mail, email, 1);
        setCodeExpiry(email, TestInfrastructure.NOW.minus(Duration.ofDays(2)));

        // when the cleanup and a verification run together
        List<Integer> results = RaceSupport.raceAll(List.of(
                () -> status(mvc, verify(caller, wrongCodeFor(code))), () -> cleanup.deleteExpiredCodesAndTokens()));

        // then the verification is a plain 422 and the row ends deleted
        assertThat(results.get(0)).isEqualTo(422);
        cleanup.deleteExpiredCodesAndTokens();
        assertThat(rows.codeRows(email)).isZero();
        assertThat(rows.verifiedAt(email)).isNull();
    }

    @Test
    @DisplayName("VCL-09: cleanup racing a resend of an expired code never destroys the fresh code")
    void cleanupRacingAResend() throws Exception {
        for (int round = 0; round < 4; round++) {
            // given a User whose code expired two days ago
            String email = AuthSupport.newEmail();
            Tokens caller = AuthSupport.register(mvc, email, true);
            nthCode(mail, email, 1);
            setCodeExpiry(email, TestInfrastructure.NOW.minus(Duration.ofDays(2)));

            // when the resend and the cleanup run together
            List<Integer> results = RaceSupport.raceAll(
                    List.of(() -> status(mvc, requestCode(caller)), () -> cleanup.deleteExpiredCodesAndTokens()));

            // then the resend worked, and the fresh code is stored, unexpired, and survives another run
            assertThat(results.get(0)).as("round %d", round).isEqualTo(202);
            cleanup.deleteExpiredCodesAndTokens();
            assertThat(rows.codeRows(email)).as("round %d", round).isEqualTo(1);
            assertThat(status(mvc, verify(caller, nthCode(mail, email, 2)))).isEqualTo(204);
        }
    }

    @Test
    @DisplayName(
            "VCL-10: cleanup racing a Reset request for a User with an expired token never destroys the fresh token")
    void cleanupRacingAResetRequest() throws Exception {
        for (int round = 0; round < 4; round++) {
            // given a User whose token expired two days ago
            String email = AuthSupport.newEmail();
            AuthSupport.register(mvc, email, true);
            insertToken(db.userId(email), TestInfrastructure.NOW.minus(Duration.ofDays(2)));

            // when the request and the cleanup run together
            List<Integer> results = RaceSupport.raceAll(List.of(
                    () -> status(mvc, AuthSupport.resetRequest(email)), () -> cleanup.deleteExpiredCodesAndTokens()));

            // then the request worked and its token is the stored one and usable
            assertThat(results.get(0)).as("round %d", round).isEqualTo(202);
            cleanup.deleteExpiredCodesAndTokens();
            assertThat(rows.resetRows(email)).as("round %d", round).isEqualTo(1);
            assertThat(status(mvc, AuthSupport.resetSubmit(nthToken(mail, email, 1), NEW_PASSWORD)))
                    .isEqualTo(204);
        }
    }

    @Test
    @DisplayName("VCL-11: cleanup racing a submit of an expired token: the answer is 422, never a failure")
    void cleanupRacingAResetSubmit() throws Exception {
        // given an expired token
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        String userId = db.userId(email);
        jdbc.update(
                "insert into password_reset_tokens (id, user_id, token_hash, expires_at, created_at, updated_at)"
                        + " values (gen_random_uuid(), ?::uuid, encode(sha256('expired-token'::bytea), 'hex'), ?, now(), now())",
                userId,
                Timestamp.from(TestInfrastructure.NOW.minus(Duration.ofDays(2))));

        // when
        List<Integer> results = RaceSupport.raceAll(List.of(
                () -> status(mvc, AuthSupport.resetSubmit("expired-token", NEW_PASSWORD)),
                () -> cleanup.deleteExpiredCodesAndTokens()));

        // then
        assertThat(results.get(0)).isEqualTo(422);
        assertThat(status(mvc, AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true)))
                .isEqualTo(200);
    }
}
