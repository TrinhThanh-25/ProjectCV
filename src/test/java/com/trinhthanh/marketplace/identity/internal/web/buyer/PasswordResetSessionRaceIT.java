package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.NEW_PASSWORD;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.nthToken;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.status;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.identity.internal.service.session.SessionCleanupService;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.HeldRowLock;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.MethodGate;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import com.trinhthanh.marketplace.testsupport.VerifyResetDb;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Audit tests (verification-reset audit): a Password reset (which revokes every Session) against refresh, logout,
 * revocation, listing and Session cleanup. Covers XFC-19..27. XFC-15 and the refresh-versus-logout and
 * refresh-versus-password-change races are {@code SessionRaceIT}; XFC-28 (access tokens live until they expire) is
 * the existing {@code PasswordResetIT}/{@code SessionsIT} policy; XFC-21 and XFC-29 are in
 * {@code VerificationResetIdempotencyIT} (PRS-09) or POLICY_CONFLICT_WITH_ADR (refresh never replays).
 */
@IntegrationTest
@AutoConfigureMockMvc
class PasswordResetSessionRaceIT {

    private static final int ROUNDS = 4;

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final VerifyResetDb rows;
    private final SessionCleanupService cleanup;
    private final DataSource dataSource;

    private final ExecutorService pool = Executors.newCachedThreadPool();

    PasswordResetSessionRaceIT(
            MockMvc mvc,
            RecordingMailSender mail,
            JdbcTemplate jdbc,
            SessionCleanupService cleanup,
            DataSource dataSource) {
        this.dataSource = dataSource;
        this.mvc = mvc;
        this.mail = mail;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.rows = new VerifyResetDb(jdbc);
        this.cleanup = cleanup;
    }

    @AfterEach
    void stopWorkers() {
        pool.shutdownNow();
    }

    private String resetToken(String email) throws Exception {
        assertThat(status(mvc, AuthSupport.resetRequest(email))).isEqualTo(202);
        return nthToken(mail, email, 1);
    }

    private static MockHttpServletRequestBuilder revokeOne(Tokens caller, String sessionId) {
        return delete("/api/v1/me/sessions/" + sessionId).header(HttpHeaders.AUTHORIZATION, caller.bearer());
    }

    private static MockHttpServletRequestBuilder revokeOthers(Tokens caller) {
        return delete("/api/v1/me/sessions").header(HttpHeaders.AUTHORIZATION, caller.bearer());
    }

    private static MockHttpServletRequestBuilder logout(Tokens caller) {
        return post("/api/v1/auth/logout").header(HttpHeaders.AUTHORIZATION, caller.bearer());
    }

    @Test
    @DisplayName(
            "XFC-19/20/22: a refresh and a reset queued on the same Session row end with it revoked and no live token")
    void refreshAndResetOnOneSessionEndRevoked() throws Exception {
        // given the Session row locked by the test, so the refresh (after it marked its token used) and the reset
        // (at its Session revocation) both wait on it
        String email = AuthSupport.newEmail();
        Tokens tokens = AuthSupport.register(mvc, email, true);
        String sessionId = db.sessionIds(email).get(0);
        String token = resetToken(email);
        HeldRowLock held =
                HeldRowLock.hold(dataSource, "select id from sessions where id = ?::uuid for update", sessionId);
        Future<org.springframework.mock.web.MockHttpServletResponse> refresh =
                pool.submit(() -> com.trinhthanh.marketplace.testsupport.VerifyResetSupport.response(
                        mvc, AuthSupport.mobileRefresh(tokens.refreshToken())));
        MethodGate.awaitBlockedOnLocks(jdbc, 1);
        Future<Integer> reset = pool.submit(() -> status(mvc, AuthSupport.resetSubmit(token, NEW_PASSWORD)));
        MethodGate.awaitBlockedOnLocks(jdbc, 2);

        // when the lock is released, so the two finish in whichever order the database picks
        held.commit();

        // then the reset worked, the Session is revoked, and no refresh token (original or replacement) works
        var refreshed = refresh.get(30, TimeUnit.SECONDS);
        assertThat(reset.get(30, TimeUnit.SECONDS)).isEqualTo(204);
        assertThat(refreshed.getStatus()).isIn(200, 401);
        assertThat(db.sessionRevokedAt(sessionId)).isNotNull();
        assertThat(status(mvc, AuthSupport.mobileRefresh(tokens.refreshToken())))
                .isEqualTo(401);
        if (refreshed.getStatus() == 200) {
            String replacement = AuthSupport.tokensOf(refreshed, true).refreshToken();
            assertThat(status(mvc, AuthSupport.mobileRefresh(replacement))).isEqualTo(401);
        }
        assertThat(rows.activeSessions(email)).isZero();
    }

    @Test
    @DisplayName(
            "XFC-20: a refresh that completed before the reset: the reset revokes the Session and the new refresh token is dead")
    void replacementRefreshTokenDiesWithTheReset() throws Exception {
        // given a completed refresh
        String email = AuthSupport.newEmail();
        Tokens tokens = AuthSupport.register(mvc, email, true);
        String replacement = AuthSupport.tokensOf(
                        mvc.perform(AuthSupport.mobileRefresh(tokens.refreshToken()))
                                .andReturn()
                                .getResponse(),
                        true)
                .refreshToken();

        // when
        assertThat(status(mvc, AuthSupport.resetSubmit(resetToken(email), NEW_PASSWORD)))
                .isEqualTo(204);

        // then
        assertThat(status(mvc, AuthSupport.mobileRefresh(replacement))).isEqualTo(401);
    }

    @Test
    @DisplayName(
            "XFC-23/24/25: a reset racing logout, revoke-one and revoke-all-others: no 5xx, no deadlock, every Session ends revoked")
    void resetRacingEveryKindOfRevocation() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            // given three Sessions and a Reset link
            String email = AuthSupport.newEmail();
            Tokens s1 = AuthSupport.register(mvc, email, true);
            Tokens s2 = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
            AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
            List<String> ids = db.sessionIds(email);
            String token = resetToken(email);

            // when the reset, a logout, a revoke-one and a revoke-all-others run together
            List<Integer> statuses = RaceSupport.raceAll(List.of(
                    () -> status(mvc, AuthSupport.resetSubmit(token, NEW_PASSWORD)),
                    () -> status(mvc, logout(s2)),
                    () -> status(mvc, revokeOne(s1, ids.get(2))),
                    () -> status(mvc, revokeOthers(s1))));

            // then none failed on the server, the reset worked, and no Session is left active
            assertThat(statuses)
                    .as("round %d", round)
                    .allSatisfy(s -> assertThat(s).isLessThan(500));
            assertThat(statuses.get(0)).as("round %d reset", round).isEqualTo(204);
            assertThat(rows.activeSessions(email)).as("round %d", round).isZero();
        }
    }

    @Test
    @DisplayName(
            "XFC-26: a reset racing the Session cleanup: no failure, the expired Session is deleted, the rest revoked")
    void resetRacingSessionCleanup() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            // given two active Sessions and one that has expired
            String email = AuthSupport.newEmail();
            AuthSupport.register(mvc, email, true);
            AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
            AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
            String expired = db.sessionIds(email).get(2);
            db.setSessionExpiry(expired, TestInfrastructure.NOW.minusSeconds(60));
            String token = resetToken(email);

            // when the reset and the cleanup run together
            List<Integer> results =
                    RaceSupport.raceAll(List.of(() -> status(mvc, AuthSupport.resetSubmit(token, NEW_PASSWORD)), () -> {
                        cleanup.deleteUnusableSessions();
                        return 0;
                    }));

            // then
            assertThat(results.get(0)).as("round %d", round).isEqualTo(204);
            assertThat(db.sessionExists(expired)).isFalse();
            assertThat(rows.activeSessions(email)).isZero();
        }
    }

    @Test
    @DisplayName("XFC-27: after a reset, the Session list of a new sign-in shows only that Session")
    void sessionListAfterAResetReflectsTheRevocation() throws Exception {
        // given two Sessions that a reset revokes
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
        assertThat(status(mvc, AuthSupport.resetSubmit(resetToken(email), NEW_PASSWORD)))
                .isEqualTo(204);

        // when the User signs in again and lists their Sessions
        Tokens fresh = AuthSupport.loginMobile(mvc, email, NEW_PASSWORD);
        String body = mvc.perform(get("/api/v1/me/sessions").header(HttpHeaders.AUTHORIZATION, fresh.bearer()))
                .andReturn()
                .getResponse()
                .getContentAsString();

        // then only the new Session is listed
        assertThat((List<?>) JsonPath.read(body, "$")).hasSize(1);
    }
}
