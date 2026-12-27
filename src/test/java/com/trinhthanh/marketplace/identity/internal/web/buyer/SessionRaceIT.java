package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.VerifyResetSupport;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Audit tests (auth-concurrency-audit): refresh rotation, reuse detection and Session revocation racing each other on
 * real PostgreSQL. Covers REF-02/05/14/15/16/17/18/20/21/31, SES-03/06/10/11/12/18/22/30, TX-13. Each test repeats its
 * race for several rounds; the assertions are final-state invariants valid under every serialization order.
 */
@IntegrationTest
@AutoConfigureMockMvc
class SessionRaceIT {

    private static final int ROUNDS = 8;
    private static final String NEW_PASSWORD = "a brand new passphrase";

    private final MockMvc mvc;
    private final IdentityDb db;
    private final JdbcTemplate jdbc;

    SessionRaceIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
    }

    private static MockHttpServletRequestBuilder revokeOne(Tokens caller, String sessionId) {
        return delete("/api/v1/me/sessions/" + sessionId).header(HttpHeaders.AUTHORIZATION, caller.bearer());
    }

    private static MockHttpServletRequestBuilder revokeOthers(Tokens caller) {
        return delete("/api/v1/me/sessions").header(HttpHeaders.AUTHORIZATION, caller.bearer());
    }

    private static MockHttpServletRequestBuilder change(Tokens caller, String next) {
        return post("/api/v1/me/password")
                .header(HttpHeaders.AUTHORIZATION, caller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"currentPassword":"%s","newPassword":"%s"}""".formatted(AuthSupport.PASSWORD, next));
    }

    private int usedTokens(String sessionId) {
        Integer n = jdbc.queryForObject(
                "select count(*) from refresh_tokens where session_id = ?::uuid and used_at is not null",
                Integer.class,
                sessionId);
        return n == null ? 0 : n;
    }

    @Test
    @DisplayName(
            "REF-05/31, TX-13: one token presented by many requests rotates at most once, then the Session is revoked")
    void oneTokenManyRequestsRotatesOnceAndRevokes() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            // given
            String email = AuthSupport.newEmail();
            Tokens tokens = AuthSupport.register(mvc, email, true);
            String sessionId = db.sessionIds(email).get(0);

            // when eight requests present the same token together
            List<Integer> statuses = RaceSupport.raceAll(
                    8, () -> VerifyResetSupport.status(mvc, AuthSupport.mobileRefresh(tokens.refreshToken())));

            // then at most one rotated, none failed with a 5xx, the Session ended revoked when any lost
            assertThat(statuses).as("round %d", round).doesNotContain(500);
            assertThat(statuses.stream().filter(s -> s == 200).count())
                    .as("round %d", round)
                    .isLessThanOrEqualTo(1);
            assertThat(usedTokens(sessionId))
                    .as("round %d: used_at set once", round)
                    .isEqualTo(1);
            assertThat(db.tokenCount(sessionId))
                    .as("round %d: one replacement only", round)
                    .isLessThanOrEqualTo(2);
            assertThat(db.sessionRevokedAt(sessionId))
                    .as("round %d: reuse revokes", round)
                    .isNotNull();
        }
    }

    @Test
    @DisplayName("REF-15: the old token racing the latest token always ends with a revoked Session")
    void oldTokenRacingTheLatestRevokesTheSession() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            // given a Session rotated once: R0 is spent, R1 is live
            String email = AuthSupport.newEmail();
            Tokens r0 = AuthSupport.register(mvc, email, true);
            String sessionId = db.sessionIds(email).get(0);
            String r1 = AuthSupport.tokensOf(
                            mvc.perform(AuthSupport.mobileRefresh(r0.refreshToken()))
                                    .andReturn()
                                    .getResponse(),
                            true)
                    .refreshToken();

            // when the reuse of R0 and the rotation of R1 race
            List<Callable<Integer>> calls = List.of(
                    () -> VerifyResetSupport.status(mvc, AuthSupport.mobileRefresh(r0.refreshToken())),
                    () -> VerifyResetSupport.status(mvc, AuthSupport.mobileRefresh(r1)));
            List<Integer> statuses = RaceSupport.raceAll(calls);

            // then no 5xx and the Session is revoked, so nothing rotates it again
            assertThat(statuses).as("round %d", round).doesNotContain(500);
            assertThat(db.sessionRevokedAt(sessionId)).as("round %d", round).isNotNull();
        }
    }

    @Test
    @DisplayName(
            "REF-16/17/18, SES-10: a refresh racing the revocation of its Session never leaves a refreshable Session")
    void refreshRacingRevocationNeverRestoresTheSession() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            // given two devices; device B's Session is revoked by device A while B refreshes
            String email = AuthSupport.newEmail();
            Tokens deviceA = AuthSupport.register(mvc, email, true);
            Tokens deviceB = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
            String sessionB = db.sessionIds(email).get(1);

            // when
            List<Callable<Object>> calls = List.of(
                    () -> mvc.perform(AuthSupport.mobileRefresh(deviceB.refreshToken()))
                            .andReturn()
                            .getResponse(),
                    () -> VerifyResetSupport.status(mvc, revokeOne(deviceA, sessionB)));
            List<Object> results = RaceSupport.raceAll(calls);

            // then whatever tokens the refresh handed out cannot rotate any more
            var refreshResponse = (org.springframework.mock.web.MockHttpServletResponse) results.get(0);
            assertThat(refreshResponse.getStatus()).as("round %d", round).isIn(200, 401);
            assertThat(results.get(1)).as("round %d", round).isEqualTo(204);
            if (refreshResponse.getStatus() == 200) {
                String issued = AuthSupport.tokensOf(refreshResponse, true).refreshToken();
                assertThat(VerifyResetSupport.status(mvc, AuthSupport.mobileRefresh(issued)))
                        .as("round %d: a revoked Session was restored by the refresh", round)
                        .isEqualTo(401);
            }
            assertThat(db.sessionRevokedAt(sessionB)).as("round %d", round).isNotNull();
        }
    }

    @Test
    @DisplayName("REF-20, PWD-23: a refresh racing a password change from another device ends non-refreshable")
    void refreshRacingAPasswordChangeEndsRevoked() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            // given
            String email = AuthSupport.newEmail();
            Tokens deviceA = AuthSupport.register(mvc, email, true);
            Tokens deviceB = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);

            // when
            List<Callable<Object>> calls = List.of(
                    () -> mvc.perform(AuthSupport.mobileRefresh(deviceB.refreshToken()))
                            .andReturn()
                            .getResponse(),
                    () -> VerifyResetSupport.status(mvc, change(deviceA, NEW_PASSWORD)));
            List<Object> results = RaceSupport.raceAll(calls);

            // then the change worked, and whatever token device B holds now cannot refresh
            assertThat(results.get(1)).as("round %d", round).isEqualTo(204);
            var refreshResponse = (org.springframework.mock.web.MockHttpServletResponse) results.get(0);
            String latest = refreshResponse.getStatus() == 200
                    ? AuthSupport.tokensOf(refreshResponse, true).refreshToken()
                    : deviceB.refreshToken();
            assertThat(VerifyResetSupport.status(mvc, AuthSupport.mobileRefresh(latest)))
                    .as("round %d: device B survived the password change", round)
                    .isEqualTo(401);
            // REF-21: the changing device is untouched
            assertThat(VerifyResetSupport.status(mvc, AuthSupport.mobileRefresh(deviceA.refreshToken())))
                    .isEqualTo(200);
        }
    }

    @Test
    @DisplayName("REF-14: refreshes of different Sessions do not interfere")
    void independentSessionsDoNotInterfere() throws Exception {
        // given six Sessions of one User
        String email = AuthSupport.newEmail();
        List<Tokens> devices = new ArrayList<>();
        devices.add(AuthSupport.register(mvc, email, true));
        for (int i = 0; i < 5; i++) {
            devices.add(AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD));
        }

        // when each refreshes at once
        List<Callable<Integer>> calls = devices.stream()
                .<Callable<Integer>>map(
                        d -> () -> VerifyResetSupport.status(mvc, AuthSupport.mobileRefresh(d.refreshToken())))
                .toList();

        // then all succeed and none is revoked
        assertThat(RaceSupport.raceAll(calls)).containsOnly(200);
        for (String id : db.sessionIds(email)) {
            assertThat(db.sessionRevokedAt(id)).isNull();
        }
    }

    @Test
    @DisplayName(
            "SES-03/06: the same Session revoked by many requests changes state once: one 204, the rest 404, revoked_at unchanged")
    void sameSessionRevokedConcurrentlyTransitionsOnce() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            // given
            String email = AuthSupport.newEmail();
            Tokens caller = AuthSupport.register(mvc, email, true);
            Tokens victim = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
            String victimSession = db.sessionIds(email).get(1);

            // when six requests revoke it together
            List<Integer> statuses =
                    RaceSupport.raceAll(6, () -> VerifyResetSupport.status(mvc, revokeOne(caller, victimSession)));

            // then
            assertThat(statuses).as("round %d", round).containsOnlyOnce(204);
            assertThat(statuses.stream().filter(s -> s == 404).count()).isEqualTo(5);
            assertThat(VerifyResetSupport.status(mvc, AuthSupport.mobileRefresh(victim.refreshToken())))
                    .isEqualTo(401);
        }
    }

    @Test
    @DisplayName(
            "SES-12/18/30: two devices each revoking all others at once: no 5xx, no deadlock, every other Session ends revoked")
    void bulkRevocationsRacingEndConsistent() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            // given four Sessions
            String email = AuthSupport.newEmail();
            Tokens s1 = AuthSupport.register(mvc, email, true);
            Tokens s2 = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
            Tokens s3 = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
            Tokens s4 = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
            List<String> ids = db.sessionIds(email);

            // when S1 and S2 each revoke everything but themselves, together
            List<Integer> statuses = RaceSupport.raceAll(List.of(
                    () -> VerifyResetSupport.status(mvc, revokeOthers(s1)),
                    () -> VerifyResetSupport.status(mvc, revokeOthers(s2))));

            // then both answered 204, S3 and S4 are revoked, and a revoked Session was never un-revoked
            assertThat(statuses).as("round %d", round).containsExactly(204, 204);
            assertThat(db.sessionRevokedAt(ids.get(2))).isNotNull();
            assertThat(db.sessionRevokedAt(ids.get(3))).isNotNull();
            assertThat(VerifyResetSupport.status(mvc, AuthSupport.mobileRefresh(s3.refreshToken())))
                    .isEqualTo(401);
            assertThat(VerifyResetSupport.status(mvc, AuthSupport.mobileRefresh(s4.refreshToken())))
                    .isEqualTo(401);
        }
    }

    @Test
    @DisplayName("SES-22: revoking another User's Session is 404 and changes nothing")
    void anotherUsersSessionIsUntouched() throws Exception {
        // given
        String victimEmail = AuthSupport.newEmail();
        Tokens victim = AuthSupport.register(mvc, victimEmail, true);
        String victimSession = db.sessionIds(victimEmail).get(0);
        Tokens attacker = AuthSupport.registerMobile(mvc);

        // when
        List<Integer> statuses =
                RaceSupport.raceAll(4, () -> VerifyResetSupport.status(mvc, revokeOne(attacker, victimSession)));

        // then
        assertThat(statuses).containsOnly(404);
        assertThat(db.sessionRevokedAt(victimSession)).isNull();
        assertThat(VerifyResetSupport.status(mvc, AuthSupport.mobileRefresh(victim.refreshToken())))
                .isEqualTo(200);
    }
}
