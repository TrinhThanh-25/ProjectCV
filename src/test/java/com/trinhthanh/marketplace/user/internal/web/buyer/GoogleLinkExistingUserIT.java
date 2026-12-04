package com.trinhthanh.marketplace.user.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nimbusds.jwt.SignedJWT;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.TestGoogleIdToken;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Google sign-in that lands in an existing User, with the unverified takeover (google-sign-in, issue 02). */
@IntegrationTest
@AutoConfigureMockMvc
class GoogleLinkExistingUserIT {

    private static final String NEW_PASSWORD = "a brand new passphrase";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final RecordingMailSender mail;

    GoogleLinkExistingUserIT(MockMvc mvc, JdbcTemplate jdbc, RecordingMailSender mail) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.mail = mail;
    }

    private static MockHttpServletRequestBuilder google(String idToken) {
        return AuthSupport.client(post("/api/v1/auth/google"), true)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"idToken":"%s"}""".formatted(idToken));
    }

    private Tokens signIn(TestGoogleIdToken.Builder token) throws Exception {
        MockHttpServletResponse response = mvc.perform(google(token.build()))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        return AuthSupport.tokensOf(response, true);
    }

    private int linkedAccounts(String sub) {
        Integer count = jdbc.queryForObject(
                "select count(*) from identity.google_accounts where google_sub = ?", Integer.class, sub);
        return count == null ? 0 : count;
    }

    private String linkedSub(String email) {
        String sub = jdbc.queryForObject(
                "select g.google_sub from identity.google_accounts g join identity.users u on u.id = g.user_id"
                        + " where u.email = ?",
                String.class,
                email);
        return Objects.requireNonNull(sub);
    }

    private static String subjectOf(Tokens tokens) throws Exception {
        return SignedJWT.parse(tokens.accessToken()).getJWTClaimsSet().getSubject();
    }

    private int loginStatus(String email, String password) throws Exception {
        return mvc.perform(AuthSupport.loginRequest(email, password, true))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    @Test
    @DisplayName("A verified User who signs in with Google by the same email lands in their account, and keeps both")
    void verifiedUserIsLinked() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens registered = AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        TestGoogleIdToken.Builder token = TestGoogleIdToken.token().email(email);

        // when
        Tokens viaGoogle = signIn(token);

        // then
        assertThat(subjectOf(viaGoogle)).isEqualTo(subjectOf(registered));
        assertThat(linkedSub(email)).isEqualTo(token.subject());
        assertThat(loginStatus(email, AuthSupport.PASSWORD)).isEqualTo(200);
        mvc.perform(AuthSupport.mobileRefresh(registered.refreshToken())).andExpect(status().isOk());
        assertThat(signIn(token)).isNotNull();
        assertThat(db.userId(email)).isEqualTo(subjectOf(viaGoogle));
    }

    @Test
    @DisplayName("The match on email ignores case and spaces in Google's email")
    void emailIsNormalisedBeforeMatching() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens registered = AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);

        // when
        Tokens viaGoogle = signIn(TestGoogleIdToken.token().email("  " + email.toUpperCase(Locale.ROOT) + " "));

        // then
        assertThat(subjectOf(viaGoogle)).isEqualTo(subjectOf(registered));
    }

    @Test
    @DisplayName("An unverified User: Google sign-in clears the password, revokes every Session and verifies the email")
    void unverifiedUserIsTakenOver() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens registered = AuthSupport.register(mvc, email, true);
        Tokens secondDevice = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
        assertThat(db.emailVerified(email)).isFalse();
        TestGoogleIdToken.Builder token = TestGoogleIdToken.token().email(email);

        // when
        Tokens viaGoogle = signIn(token);

        // then
        mvc.perform(AuthSupport.mobileRefresh(registered.refreshToken())).andExpect(status().isUnauthorized());
        mvc.perform(AuthSupport.mobileRefresh(secondDevice.refreshToken())).andExpect(status().isUnauthorized());
        mvc.perform(AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("USER_INVALID_CREDENTIALS"));
        assertThat(db.emailVerified(email)).isTrue();
        assertThat(subjectOf(viaGoogle)).isEqualTo(subjectOf(registered));
        assertThat(linkedSub(email)).isEqualTo(token.subject());
        mvc.perform(AuthSupport.mobileRefresh(viaGoogle.refreshToken())).andExpect(status().isOk());
        assertThat(db.sessionIds(email)).hasSize(3);
    }

    @Test
    @DisplayName("An unverified, locked User: the takeover clears the lock, so a Password reset logs in at once")
    void takeoverClearsTheLockout() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        for (int i = 0; i < 5; i++) {
            assertThat(loginStatus(email, "wrong password " + i)).isEqualTo(401);
        }
        assertThat(db.lockedUntil(email)).isNotNull();

        // when
        signIn(TestGoogleIdToken.token().email(email));

        // then
        assertThat(db.lockedUntil(email)).isNull();
        assertThat(db.failedLogins(email)).isZero();
        mvc.perform(AuthSupport.resetRequest(email)).andExpect(status().isAccepted());
        String resetToken = mail.awaitTo(
                        email, m -> m.text() != null && m.text().contains("/reset-password?token="))
                .resetToken();
        mvc.perform(AuthSupport.resetSubmit(resetToken, NEW_PASSWORD)).andExpect(status().isNoContent());
        assertThat(loginStatus(email, NEW_PASSWORD)).isEqualTo(200);
    }

    @Test
    @DisplayName("A second Google account with a linked User's email is 409, and the existing link is unchanged")
    void secondGoogleAccountIsAConflict() throws Exception {
        // given
        TestGoogleIdToken.Builder first = TestGoogleIdToken.token();
        signIn(first);
        TestGoogleIdToken.Builder second = TestGoogleIdToken.token().email(first.email());

        // when / then
        mvc.perform(google(second.build()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USER_GOOGLE_ACCOUNT_CONFLICT"));
        assertThat(linkedSub(first.email())).isEqualTo(first.subject());
        assertThat(linkedAccounts(second.subject())).isZero();
    }

    @Test
    @DisplayName("A conflict leaves an unverified linked User's password and Sessions alone")
    void conflictDoesNotRunTheTakeover() throws Exception {
        // given a verified password User who has linked a Google account
        String email = AuthSupport.newEmail();
        Tokens registered = AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        signIn(TestGoogleIdToken.token().email(email));

        // when
        mvc.perform(google(TestGoogleIdToken.token().email(email).build())).andExpect(status().isConflict());

        // then
        assertThat(loginStatus(email, AuthSupport.PASSWORD)).isEqualTo(200);
        mvc.perform(AuthSupport.mobileRefresh(registered.refreshToken())).andExpect(status().isOk());
    }

    @Test
    @DisplayName("A locked, linked User still signs in with Google, and password login stays locked")
    void lockoutDoesNotBlockGoogle() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        TestGoogleIdToken.Builder token = TestGoogleIdToken.token().email(email);
        signIn(token);
        for (int i = 0; i < 5; i++) {
            loginStatus(email, "wrong password " + i);
        }
        assertThat(db.lockedUntil(email)).isNotNull();

        // when
        signIn(token);

        // then
        assertThat(db.lockedUntil(email)).isNotNull();
        assertThat(loginStatus(email, AuthSupport.PASSWORD)).isEqualTo(423);
    }

    @Test
    @DisplayName("Google sign-in does not reset the failure count")
    void googleSignInKeepsTheFailureCount() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        for (int i = 0; i < 2; i++) {
            loginStatus(email, "wrong password " + i);
        }

        // when
        signIn(TestGoogleIdToken.token().email(email));

        // then
        assertThat(db.failedLogins(email)).isEqualTo(2);
    }

    @Test
    @DisplayName("A suspended User matched by email is refused, and is neither linked nor changed")
    void suspendedMatchedUserIsRefused() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        db.suspend(email);
        TestGoogleIdToken.Builder token = TestGoogleIdToken.token().email(email);
        int sessionsBefore = db.sessionIds(email).size();

        // when / then
        mvc.perform(google(token.build()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("USER_ACCOUNT_SUSPENDED"));
        assertThat(linkedAccounts(token.subject())).isZero();
        assertThat(db.emailVerified(email)).isFalse();
        assertThat(db.sessionIds(email)).hasSize(sessionsBefore);
        assertThat(loginStatus(email, AuthSupport.PASSWORD)).isEqualTo(403);
    }

    @Test
    @DisplayName("Concurrent first sign-ins with one sub for an existing email give one link, and all succeed")
    void concurrentLinkingGivesOneLink() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        TestGoogleIdToken.Builder token = TestGoogleIdToken.token().email(email);
        String idToken = token.build();
        int callers = 4;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(callers);
        try {
            List<Future<Integer>> results = new ArrayList<>();
            for (int i = 0; i < callers; i++) {
                Callable<Integer> call = () -> {
                    start.await();
                    return mvc.perform(google(idToken))
                            .andReturn()
                            .getResponse()
                            .getStatus();
                };
                results.add(pool.submit(call));
            }

            // when
            start.countDown();

            // then
            for (Future<Integer> result : results) {
                assertThat(result.get()).isEqualTo(200);
            }
        } finally {
            pool.shutdownNow();
        }
        assertThat(linkedAccounts(token.subject())).isEqualTo(1);
    }

    @Test
    @DisplayName("Many rounds of concurrent first sign-ins with one sub for an existing email never answer 409")
    void staggeredLinkingNeverConflictsWithItself() throws Exception {
        // given many Users, each signed in by a burst of callers that carry the same token
        int callers = 8;
        ExecutorService pool = Executors.newFixedThreadPool(callers);
        try {
            for (int round = 0; round < 25; round++) {
                String email = AuthSupport.newEmail();
                AuthSupport.register(mvc, email, true);
                db.markEmailVerified(email);
                TestGoogleIdToken.Builder token = TestGoogleIdToken.token().email(email);
                String idToken = token.build();
                CountDownLatch start = new CountDownLatch(1);
                List<Future<Integer>> results = new ArrayList<>();
                for (int i = 0; i < callers; i++) {
                    Callable<Integer> call = () -> {
                        start.await();
                        return mvc.perform(google(idToken))
                                .andReturn()
                                .getResponse()
                                .getStatus();
                    };
                    results.add(pool.submit(call));
                }

                // when
                start.countDown();

                // then every caller is signed in: the link of the same sub is never a conflict with itself
                for (Future<Integer> result : results) {
                    assertThat(result.get()).as("round %d", round).isEqualTo(200);
                }
                assertThat(linkedAccounts(token.subject())).isEqualTo(1);
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("Concurrent first sign-ins of two Google accounts with one email link one, and the other is 409")
    void concurrentDifferentSubsLinkOnlyOne() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        TestGoogleIdToken.Builder a = TestGoogleIdToken.token().email(email);
        TestGoogleIdToken.Builder b = TestGoogleIdToken.token().email(email);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<Integer>> results = new ArrayList<>();
            for (TestGoogleIdToken.Builder token : List.of(a, b)) {
                String idToken = token.build();
                Callable<Integer> call = () -> {
                    start.await();
                    return mvc.perform(google(idToken))
                            .andReturn()
                            .getResponse()
                            .getStatus();
                };
                results.add(pool.submit(call));
            }

            // when
            start.countDown();

            // then
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
            assertThat(statuses).containsExactlyInAnyOrder(200, 409);
        } finally {
            pool.shutdownNow();
        }
        assertThat(linkedAccounts(a.subject()) + linkedAccounts(b.subject())).isEqualTo(1);
    }
}
