package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.identity.internal.service.session.SessionCleanupService;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import com.trinhthanh.marketplace.testsupport.VerifyResetSupport;
import java.util.List;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Audit tests (auth-concurrency-audit): the operation pairs that share Session rows and were not raced yet. Covers
 * LOG-08/12, LCK-08, PWD-17/19, REF-19, SES-11/13/14/15/16/17/19/20/21, CLN-05/06/07. Each test repeats its race for
 * several rounds. The assertions hold under every serialization order, so a failure is a real inconsistency, never a
 * bad guess about which request wins.
 */
@IntegrationTest
@AutoConfigureMockMvc
class SessionPairRaceIT {

    private static final int ROUNDS = 8;
    private static final String NEW_PASSWORD = "a brand new passphrase";
    private static final String WRONG = "this is not the password";

    private final MockMvc mvc;
    private final IdentityDb db;
    private final SessionCleanupService cleanup;

    SessionPairRaceIT(MockMvc mvc, JdbcTemplate jdbc, SessionCleanupService cleanup) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.cleanup = cleanup;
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

    private static MockHttpServletRequestBuilder change(Tokens caller) {
        return post("/api/v1/me/password")
                .header(HttpHeaders.AUTHORIZATION, caller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"currentPassword":"%s","newPassword":"%s"}""".formatted(AuthSupport.PASSWORD, NEW_PASSWORD));
    }

    private int refresh(String token) throws Exception {
        return VerifyResetSupport.status(mvc, AuthSupport.mobileRefresh(token));
    }

    @Test
    @DisplayName("PWD-17, SES-15: a password change racing the logout of its own Session never restores that Session")
    void passwordChangeRacingLogoutOfTheSameSession() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            // given two devices
            String email = AuthSupport.newEmail();
            Tokens deviceA = AuthSupport.register(mvc, email, true);
            Tokens deviceB = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);

            // when A changes the password and logs out together
            List<Integer> statuses = RaceSupport.raceAll(List.of(
                    () -> VerifyResetSupport.status(mvc, change(deviceA)),
                    () -> VerifyResetSupport.status(mvc, logout(deviceA))));

            // then both answered, nothing is refreshable any more, and the new password is the current one
            assertThat(statuses).as("round %d", round).containsExactly(204, 204);
            assertThat(refresh(deviceA.refreshToken()))
                    .as("round %d: A was restored", round)
                    .isEqualTo(401);
            assertThat(refresh(deviceB.refreshToken()))
                    .as("round %d: B survived", round)
                    .isEqualTo(401);
            assertThat(VerifyResetSupport.status(mvc, AuthSupport.loginRequest(email, NEW_PASSWORD, true)))
                    .isEqualTo(200);
        }
    }

    @Test
    @DisplayName(
            "PWD-19, SES-14: a password change racing a revoke-all from another device leaves no Session refreshable except possibly the changer's")
    void passwordChangeRacingRevokeOthers() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            // given three devices
            String email = AuthSupport.newEmail();
            Tokens deviceA = AuthSupport.register(mvc, email, true);
            Tokens deviceB = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
            Tokens deviceC = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);

            // when A changes the password while B revokes every Session but its own
            List<Integer> statuses = RaceSupport.raceAll(List.of(
                    () -> VerifyResetSupport.status(mvc, change(deviceA)),
                    () -> VerifyResetSupport.status(mvc, revokeOthers(deviceB))));

            // then both worked, B and C are revoked (the change revokes B whatever the order), nothing restored
            assertThat(statuses).as("round %d", round).containsExactly(204, 204);
            assertThat(refresh(deviceB.refreshToken())).as("round %d", round).isEqualTo(401);
            assertThat(refresh(deviceC.refreshToken())).as("round %d", round).isEqualTo(401);
        }
    }

    @Test
    @DisplayName("REF-19: a refresh racing a revoke-all from another device ends non-refreshable")
    void refreshRacingRevokeOthers() throws Exception {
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
                    () -> VerifyResetSupport.status(mvc, revokeOthers(deviceA)));
            List<Object> results = RaceSupport.raceAll(calls);

            // then whatever token B holds now is dead, and A is untouched
            var refreshed = (MockHttpServletResponse) results.get(0);
            assertThat(refreshed.getStatus()).as("round %d", round).isIn(200, 401);
            assertThat(results.get(1)).isEqualTo(204);
            String latest = refreshed.getStatus() == 200
                    ? AuthSupport.tokensOf(refreshed, true).refreshToken()
                    : deviceB.refreshToken();
            assertThat(refresh(latest)).as("round %d: B was restored", round).isEqualTo(401);
            assertThat(refresh(deviceA.refreshToken())).isEqualTo(200);
        }
    }

    @Test
    @DisplayName("SES-11: revoking one Session racing revoke-all ends with that Session revoked and the caller intact")
    void revokeOneRacingRevokeOthers() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            // given
            String email = AuthSupport.newEmail();
            Tokens caller = AuthSupport.register(mvc, email, true);
            Tokens victim = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
            String victimSession = db.sessionIds(email).get(1);

            // when
            List<Integer> statuses = RaceSupport.raceAll(List.of(
                    () -> VerifyResetSupport.status(mvc, revokeOne(caller, victimSession)),
                    () -> VerifyResetSupport.status(mvc, revokeOthers(caller))));

            // then the single revoke is 204 (first) or 404 (revoke-all got there first), revoke-all is 204
            assertThat(statuses.get(0)).as("round %d", round).isIn(204, 404);
            assertThat(statuses.get(1)).isEqualTo(204);
            assertThat(db.sessionRevokedAt(victimSession)).isNotNull();
            assertThat(refresh(victim.refreshToken())).isEqualTo(401);
            assertThat(refresh(caller.refreshToken())).isEqualTo(200);
        }
    }

    @Test
    @DisplayName(
            "LOG-12, SES-13: a login racing revoke-all gives a Session that is either live or revoked, and the row agrees with what a refresh says")
    void loginRacingRevokeOthers() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            // given
            String email = AuthSupport.newEmail();
            Tokens caller = AuthSupport.register(mvc, email, true);

            // when
            List<Object> results = RaceSupport.raceAll(List.<Callable<Object>>of(
                    () -> mvc.perform(AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true))
                            .andReturn()
                            .getResponse(),
                    () -> VerifyResetSupport.status(mvc, revokeOthers(caller))));

            // then
            var login = (MockHttpServletResponse) results.get(0);
            assertThat(login.getStatus()).as("round %d", round).isEqualTo(200);
            assertThat(results.get(1)).isEqualTo(204);
            Tokens fresh = AuthSupport.tokensOf(login, true);
            String freshSession = IdentityDb.sessionIdOf(fresh.accessToken());
            boolean revoked = db.sessionRevokedAt(freshSession) != null;
            assertThat(refresh(fresh.refreshToken()))
                    .as("round %d: refresh disagrees with revoked_at=%s", round, revoked)
                    .isEqualTo(revoked ? 401 : 200);
            assertThat(refresh(caller.refreshToken())).isEqualTo(200);
        }
    }

    @Test
    @DisplayName(
            "LOG-08, LCK-08: a correct login racing a wrong one leaves the count at 0 or 1, never a lost or doubled value")
    void successRacingFailure() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            // given a User with two failures
            String email = AuthSupport.newEmail();
            AuthSupport.register(mvc, email, true);
            for (int i = 0; i < 2; i++) {
                assertThat(VerifyResetSupport.status(mvc, AuthSupport.loginRequest(email, WRONG, true)))
                        .isEqualTo(401);
            }

            // when a correct and a wrong login race
            List<Integer> statuses = RaceSupport.raceAll(List.of(
                    () -> VerifyResetSupport.status(mvc, AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true)),
                    () -> VerifyResetSupport.status(mvc, AuthSupport.loginRequest(email, WRONG, true))));

            // then success then failure leaves 1, failure then success leaves 0; 2 or 3 would be a lost reset
            assertThat(statuses).as("round %d", round).containsExactly(200, 401);
            assertThat(db.failedLogins(email)).as("round %d", round).isIn(0, 1);
            assertThat(db.lockedUntil(email)).isNull();
        }
    }

    @Test
    @DisplayName(
            "SES-19/20/21: listing Sessions while another device logs in and one is revoked returns only committed Sessions of the caller")
    void listingRacingLoginAndRevocation() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            // given
            String email = AuthSupport.newEmail();
            Tokens caller = AuthSupport.register(mvc, email, true);
            Tokens other = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
            String otherSession = db.sessionIds(email).get(1);

            // when
            List<Object> results = RaceSupport.raceAll(List.<Callable<Object>>of(
                    () -> mvc.perform(get("/api/v1/me/sessions").header(HttpHeaders.AUTHORIZATION, caller.bearer()))
                            .andReturn()
                            .getResponse(),
                    () -> VerifyResetSupport.status(mvc, AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true)),
                    () -> VerifyResetSupport.status(mvc, revokeOne(caller, otherSession))));

            // then the list answered, every listed Session exists and belongs to the caller, exactly one is current
            var list = (MockHttpServletResponse) results.get(0);
            assertThat(list.getStatus()).as("round %d", round).isEqualTo(200);
            List<String> ids = JsonPath.read(list.getContentAsString(), "$[*].id");
            List<Boolean> current = JsonPath.read(list.getContentAsString(), "$[?(@.current==true)].current");
            assertThat(db.sessionIds(email)).containsAll(ids);
            assertThat(current).hasSize(1);
            assertThat(ids).doesNotHaveDuplicates().hasSizeBetween(1, 3);
            assertThat(results.get(1)).isEqualTo(200);
            assertThat(results.get(2)).isEqualTo(204);
            assertThat(refresh(other.refreshToken())).isEqualTo(401);
        }
    }

    @Test
    @DisplayName(
            "SES-16/17, CLN-05: logout and revoke-one racing cleanup of an expired Session never fail and leave no orphan tokens")
    void revocationRacingCleanupOfAnExpiredSession() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            // given a Session that expired just now, while its owner's access token is still valid
            String email = AuthSupport.newEmail();
            Tokens caller = AuthSupport.register(mvc, email, true);
            Tokens expiring = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
            String expiredSession = db.sessionIds(email).get(1);
            db.setSessionExpiry(expiredSession, TestInfrastructure.NOW.minusSeconds(1));

            // when logout of it, revoke-one of it and the cleanup job race
            List<Object> results = RaceSupport.raceAll(List.<Callable<Object>>of(
                    () -> VerifyResetSupport.status(mvc, logout(expiring)),
                    () -> VerifyResetSupport.status(mvc, revokeOne(caller, expiredSession)),
                    cleanup::deleteUnusableSessions));

            assertThat(results.get(0)).as("round %d", round).isEqualTo(204);
            assertThat(results.get(1)).as("round %d", round).isIn(204, 404);
            // then no 5xx. Either cleanup won (Session and tokens gone) or a revocation did (the row stays 30 days
            // for reuse detection, CLN-21, revoked, with its tokens). Never a Session without tokens or tokens without
            // it.
            if (db.sessionExists(expiredSession)) {
                assertThat(db.sessionRevokedAt(expiredSession))
                        .as("round %d", round)
                        .isNotNull();
                assertThat(db.tokenCount(expiredSession)).isPositive();
            } else {
                assertThat(db.tokenCount(expiredSession)).as("round %d", round).isZero();
            }
            assertThat(refresh(expiring.refreshToken())).isEqualTo(401);
            assertThat(refresh(caller.refreshToken())).isEqualTo(200);
        }
    }

    @Test
    @DisplayName(
            "CLN-05/06/07: logout, revoke-one and a password change racing cleanup keep every just-revoked live Session, with its tokens")
    void recentRevocationsSurviveCleanup() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            // given three devices, none expired
            String email = AuthSupport.newEmail();
            Tokens deviceA = AuthSupport.register(mvc, email, true);
            Tokens deviceB = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
            Tokens deviceC = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
            List<String> ids = db.sessionIds(email);

            // when B logs out, A revokes C, and the cleanup job runs, while A also changes the password
            List<Object> results = RaceSupport.raceAll(List.<Callable<Object>>of(
                    () -> VerifyResetSupport.status(mvc, logout(deviceB)),
                    () -> VerifyResetSupport.status(mvc, revokeOne(deviceA, ids.get(2))),
                    () -> VerifyResetSupport.status(mvc, change(deviceA)),
                    cleanup::deleteUnusableSessions));

            // then revoked less than 30 days ago stays: all three rows and their tokens exist, B and C are revoked
            assertThat(results.get(0)).as("round %d", round).isEqualTo(204);
            assertThat(results.get(1)).isIn(204, 404);
            assertThat(results.get(2)).isEqualTo(204);
            assertThat(results.get(3)).isEqualTo(0);
            for (String id : ids) {
                assertThat(db.sessionExists(id))
                        .as("round %d session %s", round, id)
                        .isTrue();
                assertThat(db.tokenCount(id)).isPositive();
            }
            assertThat(db.sessionRevokedAt(ids.get(1))).isNotNull();
            assertThat(db.sessionRevokedAt(ids.get(2))).isNotNull();
            assertThat(refresh(deviceB.refreshToken())).isEqualTo(401);
            assertThat(refresh(deviceC.refreshToken())).isEqualTo(401);
        }
    }
}
