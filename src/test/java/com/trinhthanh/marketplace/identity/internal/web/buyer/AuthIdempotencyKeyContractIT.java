package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.VerifyResetSupport;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Audit tests (auth-concurrency-audit): the credential-endpoint contract of the accepted rules
 * (concurrency.md#idempotent-requests, ADR draft-credential-endpoints-never-replay). An {@code Idempotency-Key} on
 * /api/v1/auth/... changes nothing: a retry is a new logical request, so login opens another Session and a refresh
 * retried with the same token is Reuse. These replace the prompt's replay rows (IDM-*, REG-01, LOG-01/04, REF-01 ...),
 * which conflict with the ADR and are reported as POLICY_CONFLICT_WITH_ADR, not tested. Covers IDM-07 (partly), IDM-38.
 */
@IntegrationTest
@AutoConfigureMockMvc
class AuthIdempotencyKeyContractIT {

    private final MockMvc mvc;
    private final IdentityDb db;

    AuthIdempotencyKeyContractIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
    }

    @Test
    @DisplayName("A login retried with the same Idempotency-Key opens a second independent Session")
    void keyedLoginOpensAnotherSession() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);

        // when
        var first = mvc.perform(AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true)
                        .header("Idempotency-Key", "k-1"))
                .andReturn()
                .getResponse();
        var second = mvc.perform(AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true)
                        .header("Idempotency-Key", "k-1"))
                .andReturn()
                .getResponse();

        // then
        assertThat(first.getStatus()).isEqualTo(200);
        assertThat(second.getStatus()).isEqualTo(200);
        assertThat(AuthSupport.tokensOf(second, true).refreshToken())
                .isNotEqualTo(AuthSupport.tokensOf(first, true).refreshToken());
        assertThat(db.sessionIds(email)).hasSize(3);
    }

    @Test
    @DisplayName("A registration retried with the same Idempotency-Key is 409 USER email taken, not a replay")
    void keyedRegistrationIsNotReplayed() throws Exception {
        // given
        String email = AuthSupport.newEmail();

        // when
        int first = VerifyResetSupport.status(
                mvc,
                AuthSupport.registerRequest(email, AuthSupport.PASSWORD, true).header("Idempotency-Key", "k-2"));
        int second = VerifyResetSupport.status(
                mvc,
                AuthSupport.registerRequest(email, AuthSupport.PASSWORD, true).header("Idempotency-Key", "k-2"));

        // then
        assertThat(first).isEqualTo(201);
        assertThat(second).isEqualTo(409);
        assertThat(db.sessionIds(email)).hasSize(1);
    }

    @Test
    @DisplayName("A refresh retried with the same key and the same token is Reuse: 401 and the Session is revoked")
    void keyedRefreshRetryIsReuse() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens tokens = AuthSupport.register(mvc, email, true);
        String sessionId = db.sessionIds(email).get(0);

        // when
        int first = VerifyResetSupport.status(
                mvc, AuthSupport.mobileRefresh(tokens.refreshToken()).header("Idempotency-Key", "k-3"));
        int second = VerifyResetSupport.status(
                mvc, AuthSupport.mobileRefresh(tokens.refreshToken()).header("Idempotency-Key", "k-3"));

        // then
        assertThat(first).isEqualTo(200);
        assertThat(second).isEqualTo(401);
        assertThat(db.sessionRevokedAt(sessionId)).isNotNull();
    }

    @Test
    @DisplayName("Concurrent logins sharing one key open one Session each (no cross-request coalescing)")
    void concurrentKeyedLoginsAreIndependent() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);

        // when
        List<Integer> statuses = RaceSupport.raceAll(
                4,
                () -> VerifyResetSupport.status(
                        mvc,
                        AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true)
                                .header("Idempotency-Key", "same")));

        // then
        assertThat(statuses).containsOnly(200);
        assertThat(db.sessionIds(email)).hasSize(5);
    }
}
