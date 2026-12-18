package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.prove;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.start;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.TestGoogleIdToken;
import com.trinhthanh.marketplace.testsupport.VerifyResetSupport;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Catalog-stock audit P1: a Google sign-in racing other identity writes (GSI-40/41/42/45/47/49). Either order of each
 * pair is legal, so the assertions are the invariants: no 5xx, one User per email, at most one link per Google subject,
 * and no live credential of an unverified registrant once a takeover has happened.
 */
@IntegrationTest
@AutoConfigureMockMvc
class GoogleRacesIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final RecordingMailSender mail;

    GoogleRacesIT(MockMvc mvc, JdbcTemplate jdbc, RecordingMailSender mail) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.mail = mail;
    }

    private MockHttpServletResponse send(MockHttpServletRequestBuilder request) throws Exception {
        return VerifyResetSupport.response(mvc, request);
    }

    private Callable<MockHttpServletResponse> call(MockHttpServletRequestBuilder request) {
        return () -> send(request);
    }

    private static MockHttpServletRequestBuilder google(String idToken) {
        return AuthSupport.client(post("/api/v1/auth/google"), true)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"idToken":"%s"}""".formatted(idToken));
    }

    private int users(String email) {
        return java.util.Objects.requireNonNull(
                jdbc.queryForObject("select count(*) from users where email = ?", Integer.class, email));
    }

    @Test
    @DisplayName("GSI-40: a Google sign-in racing a local registration of the same new email leaves one User")
    void googleRacingRegistration() throws Exception {
        String email = AuthSupport.newEmail();
        List<MockHttpServletResponse> r = RaceSupport.raceAll(List.of(
                call(google(TestGoogleIdToken.token().email(email).build())),
                call(AuthSupport.registerRequest(email, AuthSupport.PASSWORD, true))));
        assertThat(r).allSatisfy(x -> assertThat(x.getStatus()).isLessThan(500));
        assertThat(users(email)).isEqualTo(1);
    }

    @Test
    @DisplayName(
            "GSI-41: a Google takeover racing the Email verification of the unverified User leaves one verified User")
    void googleRacingEmailVerification() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        String code = mail.awaitTo(email).verificationCode();
        List<MockHttpServletResponse> r = RaceSupport.raceAll(List.of(
                call(google(TestGoogleIdToken.token().email(email).build())),
                call(VerifyResetSupport.verify(t, code))));
        assertThat(r).allSatisfy(x -> assertThat(x.getStatus()).isLessThan(500));
        assertThat(users(email)).isEqualTo(1);
        assertThat(db.emailVerified(email)).isTrue();
        assertThat(jdbc.queryForObject(
                        "select count(*) from google_accounts where user_id = ?::uuid",
                        Integer.class,
                        db.userId(email)))
                .isEqualTo(1);
    }

    @Test
    @DisplayName(
            "GSI-42: a Google takeover racing a Password reset leaves one User, and the reset link works only once")
    void googleRacingPasswordReset() throws Exception {
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        assertThat(send(AuthSupport.resetRequest(email)).getStatus()).isEqualTo(202);
        String link = VerifyResetSupport.nthToken(mail, email, 1);
        List<MockHttpServletResponse> r = RaceSupport.raceAll(List.of(
                call(google(TestGoogleIdToken.token().email(email).build())),
                call(AuthSupport.resetSubmit(link, "a brand new passphrase"))));
        assertThat(r).allSatisfy(x -> assertThat(x.getStatus()).isLessThan(500));
        assertThat(users(email)).isEqualTo(1);
        assertThat(send(AuthSupport.resetSubmit(link, "another new passphrase")).getStatus())
                .as("the link is single use")
                .isBetween(400, 499);
    }

    @Test
    @DisplayName("GSI-45: a takeover racing a refresh leaves no live refresh chain for the first registrant")
    void googleRacingRefresh() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        List<MockHttpServletResponse> r = RaceSupport.raceAll(List.of(
                call(google(TestGoogleIdToken.token().email(email).build())),
                call(AuthSupport.mobileRefresh(t.refreshToken()))));
        assertThat(r.get(0).getStatus()).isEqualTo(200);
        assertThat(r.get(1).getStatus()).isIn(200, 401);
        if (send(AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true)).getStatus() == 401) {
            // the registrant's password is dead, so their refresh chain must be too
            if (r.get(1).getStatus() == 200) {
                assertThat(send(AuthSupport.mobileRefresh(
                                        AuthSupport.tokensOf(r.get(1), true).refreshToken()))
                                .getStatus())
                        .as("the refresh token the racing refresh issued")
                        .isEqualTo(401);
            }
            assertThat(send(AuthSupport.mobileRefresh(t.refreshToken())).getStatus())
                    .isEqualTo(401);
        }
    }

    @Test
    @DisplayName(
            "GSI-47: a Google sign-in racing an Email change proof to the same address leaves one User with that email")
    void googleRacingEmailChangeProof() throws Exception {
        String email = AuthSupport.newEmail();
        String target = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        assertThat(send(start(t, target, AuthSupport.PASSWORD)).getStatus()).isEqualTo(202);
        String code = mail.awaitTo(target).verificationCode();
        List<MockHttpServletResponse> r = RaceSupport.raceAll(
                List.of(call(google(TestGoogleIdToken.token().email(target).build())), call(prove(t, code))));
        assertThat(r).allSatisfy(x -> assertThat(x.getStatus()).isLessThan(500));
        assertThat(users(target)).isEqualTo(1);
    }

    @Test
    @DisplayName("GSI-49: one Google subject presented for two different Users at once is linked to at most one")
    void oneSubjectForTwoUsers() throws Exception {
        String e1 = AuthSupport.newEmail();
        String e2 = AuthSupport.newEmail();
        Tokens u1 = AuthSupport.register(mvc, e1, true);
        Tokens u2 = AuthSupport.register(mvc, e2, true);
        db.markEmailVerified(e1);
        db.markEmailVerified(e2);
        assertThat(u1).isNotNull();
        assertThat(u2).isNotNull();
        String sub = "sub-" + UUID.randomUUID();
        List<MockHttpServletResponse> r = RaceSupport.raceAll(List.of(
                call(google(TestGoogleIdToken.token().subject(sub).email(e1).build())),
                call(google(TestGoogleIdToken.token().subject(sub).email(e2).build()))));
        assertThat(r).allSatisfy(x -> assertThat(x.getStatus()).isLessThan(500));
        assertThat(jdbc.queryForObject("select count(*) from google_accounts where google_sub = ?", Integer.class, sub))
                .isEqualTo(1);
    }
}
