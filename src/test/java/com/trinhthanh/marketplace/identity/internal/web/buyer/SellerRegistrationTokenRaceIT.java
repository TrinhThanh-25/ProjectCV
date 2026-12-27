package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.HeldRowLock;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.MethodGate;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import com.trinhthanh.marketplace.testsupport.VerifyResetSupport;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import javax.sql.DataSource;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Catalog-stock audit, SLR-14/15/23 (P0): Seller registration reissues the caller's Session tokens
 * ({@code SessionService.reissue}: read the Session, delete its unused refresh tokens, issue new ones). A registration
 * is parked at its delete of the unused tokens (a held row lock), after it read the live Session, a competing session
 * operation runs, then the registration resumes.
 */
@IntegrationTest
@AutoConfigureMockMvc
class SellerRegistrationTokenRaceIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final JdbcTemplate jdbc;
    private final ExecutorService pool = Executors.newCachedThreadPool();
    private final DataSource dataSource;
    private final com.trinhthanh.marketplace.testsupport.RecordingMailSender mail;
    private @Nullable HeldRowLock held;

    SellerRegistrationTokenRaceIT(
            MockMvc mvc,
            JdbcTemplate jdbc,
            DataSource dataSource,
            com.trinhthanh.marketplace.testsupport.RecordingMailSender mail) {
        this.mail = mail;
        this.dataSource = dataSource;
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
    }

    @AfterEach
    void stopWorkers() throws Exception {
        release();
        pool.shutdownNow();
    }

    private void release() throws Exception {
        if (held != null) {
            held.commit();
            held = null;
        }
    }

    /**
     * Parks a registration inside {@code reissue}, after it read the live Session: the test holds a row lock on the
     * Session's unused refresh token, so the registration waits at its "delete unused tokens" step.
     */
    private Future<MockHttpServletResponse> registrationParkedAtTokenDelete(Tokens buyer, String sessionId)
            throws Exception {
        held = HeldRowLock.hold(
                dataSource, "select 1 from refresh_tokens where session_id = ?::uuid for update", sessionId);
        Future<MockHttpServletResponse> registration =
                pool.submit(() -> mvc.perform(SellerSupport.registrationRequest(buyer, true))
                        .andReturn()
                        .getResponse());
        MethodGate.awaitBlockedOnLock(jdbc);
        return registration;
    }

    @Test
    @DisplayName("SLR-15/23: a registration that read a live Session, then a committed logout, resurrects nothing")
    void registrationRacingLogoutLeavesNoUsableToken() throws Exception {
        // given a verified Buyer and a registration parked after its token delete
        String email = AuthSupport.newEmail();
        Tokens buyer = AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        String sessionId = IdentityDb.sessionIdOf(buyer.accessToken());
        Future<MockHttpServletResponse> registration = registrationParkedAtTokenDelete(buyer, sessionId);

        // when the User logs out (the Session is revoked and committed), then the registration resumes
        assertThat(VerifyResetSupport.status(
                        mvc, post("/api/v1/auth/logout").header(HttpHeaders.AUTHORIZATION, buyer.bearer())))
                .isEqualTo(204);
        release();
        MockHttpServletResponse response = registration.get(30, TimeUnit.SECONDS);

        // then the Session stays revoked and no refresh token of it can be used
        assertThat(db.sessionRevokedAt(sessionId)).as("revoked_at").isNotNull();
        if (response.getStatus() == 200) {
            Tokens issued = AuthSupport.tokensOf(response, true);
            assertThat(VerifyResetSupport.status(mvc, AuthSupport.mobileRefresh(issued.refreshToken())))
                    .as("a refresh token issued for a revoked Session")
                    .isEqualTo(401);
        } else {
            assertThat(response.getStatus()).isEqualTo(401);
        }
        assertThat(VerifyResetSupport.status(mvc, AuthSupport.mobileRefresh(buyer.refreshToken())))
                .isEqualTo(401);
    }

    @Test
    @DisplayName("SLR-14: a refresh of the old token racing a registration's reissue never revokes the live Session")
    void registrationRacingRefreshKeepsTheSessionAlive() throws Exception {
        // given a verified Buyer and a registration parked after it deleted the unused token T0
        String email = AuthSupport.newEmail();
        Tokens buyer = AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        String sessionId = IdentityDb.sessionIdOf(buyer.accessToken());
        Future<MockHttpServletResponse> registration = registrationParkedAtTokenDelete(buyer, sessionId);

        // when a refresh with T0 runs meanwhile (it may wait on the locked row), then the registration commits
        Future<Integer> refresh =
                pool.submit(() -> VerifyResetSupport.status(mvc, AuthSupport.mobileRefresh(buyer.refreshToken())));
        try {
            refresh.get(3, TimeUnit.SECONDS);
        } catch (TimeoutException waiting) {
            // waiting on the registration's delete: the release below lets both finish
        }
        release();
        MockHttpServletResponse response = registration.get(30, TimeUnit.SECONDS);
        int refreshStatus = refresh.get(30, TimeUnit.SECONDS);

        // then the registration succeeded, the stale refresh was refused or won cleanly, and the Session is alive
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(refreshStatus).isIn(200, 401);
        assertThat(db.sessionRevokedAt(sessionId))
                .as("a stale token must not trigger a false Reuse revocation (refresh answered %s)", refreshStatus)
                .isNull();
        Tokens issued = AuthSupport.tokensOf(response, true);
        assertThat(VerifyResetSupport.status(mvc, AuthSupport.mobileRefresh(issued.refreshToken())))
                .as("the token the registration issued")
                .isEqualTo(200);
        assertThat(jdbc.queryForObject("select count(*) from user_roles where role = 'SELLER'", Integer.class))
                .isEqualTo(1);
    }

    @Test
    @DisplayName(
            "SLR-16: a registration that read a live Session, then a committed password change, resurrects no token")
    void registrationRacingPasswordChange() throws Exception {
        // given a verified Buyer and a registration parked after its token delete
        String email = AuthSupport.newEmail();
        Tokens buyer = AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        String sessionId = IdentityDb.sessionIdOf(buyer.accessToken());
        Future<MockHttpServletResponse> registration = registrationParkedAtTokenDelete(buyer, sessionId);

        // when the password changes (committed, sessions revoked per the credential policy), then the registration
        // resumes
        Future<Integer> change = pool.submit(() -> VerifyResetSupport.status(
                mvc,
                post("/api/v1/me/password")
                        .header(HttpHeaders.AUTHORIZATION, buyer.bearer())
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("""
                        {"currentPassword":"%s","newPassword":"a brand new passphrase"}""".formatted(AuthSupport.PASSWORD))));
        try {
            change.get(3, TimeUnit.SECONDS);
        } catch (TimeoutException waiting) {
            // waiting on the held token row: the release below lets both finish
        }
        release();
        MockHttpServletResponse response = registration.get(30, TimeUnit.SECONDS);
        assertThat(change.get(30, TimeUnit.SECONDS)).isEqualTo(204);

        // then no refresh token of a Session the change revoked is usable, and the old password is dead
        boolean revoked = db.sessionRevokedAt(sessionId) != null;
        if (response.getStatus() == 200 && revoked) {
            Tokens issued = AuthSupport.tokensOf(response, true);
            assertThat(VerifyResetSupport.status(mvc, AuthSupport.mobileRefresh(issued.refreshToken())))
                    .as("a refresh token issued for a revoked Session")
                    .isEqualTo(401);
        }
        assertThat(VerifyResetSupport.status(mvc, AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true)))
                .isEqualTo(401);
        assertThat(db.roles(email)).containsOnlyOnce("BUYER");
    }

    @Test
    @DisplayName(
            "SLR-17: a registration that read a live Session, then a committed password reset, resurrects no token")
    void registrationRacingPasswordReset() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens buyer = AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        String sessionId = IdentityDb.sessionIdOf(buyer.accessToken());
        assertThat(VerifyResetSupport.status(mvc, AuthSupport.resetRequest(email)))
                .isEqualTo(202);
        String link = com.trinhthanh.marketplace.testsupport.VerifyResetSupport.nthToken(mail, email, 1);
        Future<MockHttpServletResponse> registration = registrationParkedAtTokenDelete(buyer, sessionId);

        Future<Integer> reset = pool.submit(
                () -> VerifyResetSupport.status(mvc, AuthSupport.resetSubmit(link, "a brand new passphrase")));
        try {
            reset.get(3, TimeUnit.SECONDS);
        } catch (TimeoutException waiting) {
            // waiting on the held token row: the release below lets both finish
        }
        release();
        MockHttpServletResponse response = registration.get(30, TimeUnit.SECONDS);
        assertThat(reset.get(30, TimeUnit.SECONDS)).isEqualTo(204);

        if (response.getStatus() == 200 && db.sessionRevokedAt(sessionId) != null) {
            Tokens issued = AuthSupport.tokensOf(response, true);
            assertThat(VerifyResetSupport.status(mvc, AuthSupport.mobileRefresh(issued.refreshToken())))
                    .as("a refresh token issued for a revoked Session")
                    .isEqualTo(401);
        }
        assertThat(VerifyResetSupport.status(mvc, AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true)))
                .isEqualTo(401);
    }

    @Test
    @DisplayName(
            "SLR-19/22: an ADMIN grant committed while a registration is parked loses no role, and a refresh sees all three")
    void registrationRacingAnAdminGrant() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens buyer = AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        String sessionId = IdentityDb.sessionIdOf(buyer.accessToken());
        Future<MockHttpServletResponse> registration = registrationParkedAtTokenDelete(buyer, sessionId);

        db.grantAdmin(email);
        release();
        MockHttpServletResponse response = registration.get(30, TimeUnit.SECONDS);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(db.roles(email)).containsExactlyInAnyOrder("BUYER", "SELLER", "ADMIN");
        Tokens issued = AuthSupport.tokensOf(response, true);
        MockHttpServletResponse refreshed = mvc.perform(AuthSupport.mobileRefresh(issued.refreshToken()))
                .andReturn()
                .getResponse();
        assertThat(refreshed.getStatus()).isEqualTo(200);
        String access = com.jayway.jsonpath.JsonPath.read(refreshed.getContentAsString(), "$.accessToken");
        String claims = new String(
                java.util.Base64.getUrlDecoder()
                        .decode(access.substring(access.indexOf('.') + 1, access.lastIndexOf('.'))),
                java.nio.charset.StandardCharsets.UTF_8);
        assertThat(claims).contains("SELLER").contains("ADMIN").contains("BUYER");
    }

    @Test
    @DisplayName("SLR-24: one registration leaves exactly one unused refresh token for the Session")
    void oneRegistrationLeavesOneUsableToken() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens buyer = AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        String sessionId = IdentityDb.sessionIdOf(buyer.accessToken());
        MockHttpServletResponse response = mvc.perform(SellerSupport.registrationRequest(buyer, true))
                .andReturn()
                .getResponse();
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(jdbc.queryForObject(
                        "select count(*) from refresh_tokens where session_id = ?::uuid and used_at is null",
                        Integer.class,
                        sessionId))
                .isEqualTo(1);
        assertThat(VerifyResetSupport.status(
                        mvc,
                        AuthSupport.mobileRefresh(
                                AuthSupport.tokensOf(response, true).refreshToken())))
                .isEqualTo(200);
    }
}
