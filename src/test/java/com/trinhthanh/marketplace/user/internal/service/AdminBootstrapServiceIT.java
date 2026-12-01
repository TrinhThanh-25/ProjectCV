package com.trinhthanh.marketplace.user.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jwt.SignedJWT;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CapturedMail;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Admins from configuration (admin-user-management, ticket 02). The emails are listed in {@code application-test.yml},
 * one per test, because Users are never truncated.
 */
@IntegrationTest
@AutoConfigureMockMvc
class AdminBootstrapServiceIT {

    private static final String NEW_PASSWORD = "a brand new passphrase";

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final AdminBootstrapService bootstrap;
    private final IdentityDb db;

    AdminBootstrapServiceIT(MockMvc mvc, RecordingMailSender mail, AdminBootstrapService bootstrap, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.mail = mail;
        this.bootstrap = bootstrap;
        this.db = new IdentityDb(jdbc);
    }

    @SuppressWarnings("unchecked")
    private static List<String> rolesInToken(String accessToken) throws Exception {
        return (List<String>) SignedJWT.parse(accessToken).getJWTClaimsSet().getClaim("roles");
    }

    @Test
    @DisplayName("A listed email that registers and verifies gets ADMIN in the next refreshed access token")
    void verifyGrantsAdmin() throws Exception {
        // given
        String email = "bootstrap-verify@example.com";
        Tokens signedIn = AuthSupport.register(mvc, email, true);
        assertThat(rolesInToken(signedIn.accessToken())).doesNotContain("ADMIN");
        String code = mail.awaitTo(email).verificationCode();

        // when
        mvc.perform(post("/api/v1/me/email-verification")
                        .header(HttpHeaders.AUTHORIZATION, signedIn.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"%s"}""".formatted(code)))
                .andExpect(status().isNoContent());
        String refreshed = JsonPath.read(
                mvc.perform(AuthSupport.mobileRefresh(signedIn.refreshToken()))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.accessToken");

        // then
        assertThat(db.roles(email)).containsExactly("ADMIN", "BUYER");
        assertThat(rolesInToken(refreshed)).contains("ADMIN");
    }

    @Test
    @DisplayName("A listed but unverified email gets nothing at startup")
    void unverifiedGetsNothing() throws Exception {
        // given
        String email = "bootstrap-unverified@example.com";
        AuthSupport.register(mvc, email, true);

        // when
        bootstrap.grantAll();

        // then
        assertThat(db.roles(email)).containsExactly("BUYER");
    }

    @Test
    @DisplayName("A Password reset on a listed email grants ADMIN")
    void resetGrantsAdmin() throws Exception {
        // given
        String email = "bootstrap-reset@example.com";
        AuthSupport.register(mvc, email, true);
        mvc.perform(AuthSupport.resetRequest(email)).andExpect(status().isAccepted());
        String token = mail.awaitTo(
                        email, (CapturedMail m) -> m.text() != null && m.text().contains("/reset-password?token="))
                .resetToken();

        // when
        mvc.perform(AuthSupport.resetSubmit(token, NEW_PASSWORD)).andExpect(status().isNoContent());

        // then
        assertThat(db.roles(email)).containsExactly("ADMIN", "BUYER");
        Tokens next = AuthSupport.loginMobile(mvc, email, NEW_PASSWORD);
        assertThat(rolesInToken(next.accessToken())).contains("ADMIN");
    }

    @Test
    @DisplayName("Running the startup check twice leaves one role row")
    void startupCheckTwice() throws Exception {
        // given
        String email = "bootstrap-repeat@example.com";
        AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);

        // when
        bootstrap.grantAtStartup();
        bootstrap.grantAtStartup();

        // then
        assertThat(db.roles(email)).containsExactly("ADMIN", "BUYER");
    }

    @Test
    @DisplayName("Running the startup check in parallel leaves one role row")
    void startupCheckInParallel() throws Exception {
        // given
        String email = "bootstrap-parallel@example.com";
        AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        int threads = 6;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Future<?>> runs = new ArrayList<>();

        // when
        try {
            for (int i = 0; i < threads; i++) {
                runs.add(pool.submit(() -> {
                    start.await();
                    bootstrap.grantAll();
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> run : runs) {
                run.get();
            }
        } finally {
            pool.shutdownNow();
        }

        // then
        assertThat(db.roles(email)).containsExactly("ADMIN", "BUYER");
    }

    @Test
    @DisplayName("An Admin whose email is no longer on the list keeps the role when the check runs")
    void removingTheEmailKeepsTheRole() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        db.grantAdmin(email);

        // when
        bootstrap.grantAll();

        // then
        assertThat(db.roles(email)).containsExactly("ADMIN", "BUYER");
    }

    @Test
    @DisplayName("A verified email that is not on the list gets nothing")
    void unlistedGetsNothing() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);

        // when
        bootstrap.grantAll();

        // then
        assertThat(db.roles(email)).containsExactly("BUYER");
    }

    @Test
    @DisplayName("A suspended listed User who verifies their email is not granted ADMIN")
    void suspendedIsSkippedOnVerify() throws Exception {
        // given
        String email = "bootstrap-suspended-verify@example.com";
        Tokens signedIn = AuthSupport.register(mvc, email, true);
        String code = mail.awaitTo(email).verificationCode();
        db.suspend(email);

        // when
        mvc.perform(post("/api/v1/me/email-verification")
                        .header(HttpHeaders.AUTHORIZATION, signedIn.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"%s"}""".formatted(code)))
                .andExpect(status().isNoContent());

        // then
        assertThat(db.emailVerified(email)).isTrue();
        assertThat(db.roles(email)).containsExactly("BUYER");
    }

    @Test
    @DisplayName("A suspended listed User is skipped")
    void suspendedIsSkipped() throws Exception {
        // given
        String email = "bootstrap-suspended@example.com";
        AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        db.suspend(email);

        // when
        bootstrap.grantAll();

        // then
        assertThat(db.roles(email)).containsExactly("BUYER");
    }
}
