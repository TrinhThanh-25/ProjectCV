package com.trinhthanh.marketplace.user.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jwt.SignedJWT;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.TestGoogleIdToken;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import com.trinhthanh.marketplace.user.EmailVerificationRequestedEvent;
import com.trinhthanh.marketplace.user.UserRegisteredEvent;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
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
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Google sign-in for new and returning Users (google-sign-in, issue 01), seen from the API. */
@IntegrationTest
@AutoConfigureMockMvc
@RecordApplicationEvents
class GoogleSignInIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;

    GoogleSignInIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
    }

    private static MockHttpServletRequestBuilder google(String idToken, boolean mobile) {
        return AuthSupport.client(post("/api/v1/auth/google"), mobile)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"idToken":"%s"}""".formatted(idToken));
    }

    private MockHttpServletResponse signIn(TestGoogleIdToken.Builder token, boolean mobile) throws Exception {
        return mvc.perform(google(token.build(), mobile))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
    }

    private int users(String email) {
        Integer count =
                jdbc.queryForObject("select count(*) from identity.users where email = ?", Integer.class, email);
        return count == null ? 0 : count;
    }

    private int linkedAccounts(String sub) {
        Integer count = jdbc.queryForObject(
                "select count(*) from identity.google_account where google_sub = ?", Integer.class, sub);
        return count == null ? 0 : count;
    }

    private static String subjectOf(Tokens tokens) throws Exception {
        return SignedJWT.parse(tokens.accessToken()).getJWTClaimsSet().getSubject();
    }

    private void assertRejected(TestGoogleIdToken.Builder token, int status, String code) throws Exception {
        mvc.perform(google(token.build(), true))
                .andExpect(status().is(status))
                .andExpect(jsonPath("$.code").value(code));
        assertThat(users(token.email())).isZero();
        assertThat(linkedAccounts(token.subject())).isZero();
    }

    @Test
    @DisplayName(
            "A new Google account as a browser: 200, the access token in the body, the refresh token in the cookie")
    void newUserAsBrowser() throws Exception {
        // when
        MockHttpServletResponse response = signIn(TestGoogleIdToken.token(), false);

        // then
        assertThat(JsonPath.<String>read(response.getContentAsString(), "$.tokenType"))
                .isEqualTo("Bearer");
        assertThat(JsonPath.<Integer>read(response.getContentAsString(), "$.expiresIn"))
                .isEqualTo(900);
        assertThat(JsonPath.<Object>read(response.getContentAsString(), "$.refreshToken"))
                .isNull();
        assertThat(AuthSupport.setCookie(response))
                .startsWith("refresh_token=")
                .contains("HttpOnly")
                .contains("SameSite=Strict")
                .contains("Path=/api/v1/auth/refresh");
    }

    @Test
    @DisplayName("A mobile client gets both tokens in the body and no cookie")
    void newUserAsMobile() throws Exception {
        // when
        MockHttpServletResponse response = signIn(TestGoogleIdToken.token(), true);

        // then
        assertThat(JsonPath.<String>read(response.getContentAsString(), "$.refreshToken"))
                .isNotBlank();
        assertThat(AuthSupport.setCookie(response)).isNull();
    }

    @Test
    @DisplayName("A new Google User is a BUYER with a verified email, and only UserRegisteredEvent is published")
    void newUserIsABuyerAndVerified(ApplicationEvents events) throws Exception {
        // given
        TestGoogleIdToken.Builder token = TestGoogleIdToken.token().email("  New.Google@Example.COM ");

        // when
        Tokens tokens = AuthSupport.tokensOf(signIn(token, true), true);

        // then
        String email = "new.google@example.com";
        assertThat(db.roles(email)).containsExactly("BUYER");
        assertThat(SignedJWT.parse(tokens.accessToken()).getJWTClaimsSet().getStringListClaim("roles"))
                .containsExactly("BUYER");
        assertThat(db.emailVerified(email)).isTrue();
        assertThat(subjectOf(tokens)).isEqualTo(db.userId(email));
        List<UserRegisteredEvent> registered = events.stream(UserRegisteredEvent.class)
                .filter(event -> event.email().equals(email))
                .toList();
        assertThat(registered).hasSize(1);
        assertThat(registered.get(0).userId().value().toString()).isEqualTo(db.userId(email));
        assertThat(registered.get(0).displayName()).isEqualTo("Test Google User");
        assertThat(events.stream(EmailVerificationRequestedEvent.class)
                        .filter(e -> e.email().equals(email)))
                .isEmpty();
    }

    @Test
    @DisplayName("The access token works on a /me call, and carries no email or Google sub")
    void accessTokenWorksAndHasNoPii() throws Exception {
        // given
        TestGoogleIdToken.Builder token = TestGoogleIdToken.token();

        // when
        Tokens tokens = AuthSupport.tokensOf(signIn(token, true), true);

        // then
        mvc.perform(get("/api/v1/me/sessions").header(HttpHeaders.AUTHORIZATION, tokens.bearer()))
                .andExpect(status().isOk());
        String claims = SignedJWT.parse(tokens.accessToken()).getJWTClaimsSet().toString();
        assertThat(claims).doesNotContain(token.email()).doesNotContain(token.subject());
    }

    @Test
    @DisplayName("The display name comes from the Google name, trimmed and cut to 100 characters")
    void displayNameFromName(ApplicationEvents events) throws Exception {
        // given
        TestGoogleIdToken.Builder named = TestGoogleIdToken.token().name("  Alice Nguyen  ");
        TestGoogleIdToken.Builder tooLong = TestGoogleIdToken.token().name("n".repeat(120));

        // when
        signIn(named, true);
        signIn(tooLong, true);

        // then
        assertThat(displayNameOf(events, named.email())).isEqualTo("Alice Nguyen");
        assertThat(displayNameOf(events, tooLong.email())).isEqualTo("n".repeat(100));
    }

    @Test
    @DisplayName("A missing or blank Google name falls back to the local part of the email")
    void displayNameFallsBackToTheLocalPart(ApplicationEvents events) throws Exception {
        // given
        TestGoogleIdToken.Builder missing =
                TestGoogleIdToken.token().email("no.name@example.com").name(null);
        TestGoogleIdToken.Builder blank =
                TestGoogleIdToken.token().email("blank.name@example.com").name("   ");

        // when
        signIn(missing, true);
        signIn(blank, true);

        // then
        assertThat(displayNameOf(events, "no.name@example.com")).isEqualTo("no.name");
        assertThat(displayNameOf(events, "blank.name@example.com")).isEqualTo("blank.name");
    }

    private static String displayNameOf(ApplicationEvents events, String email) {
        return events.stream(UserRegisteredEvent.class)
                .filter(event -> event.email().equals(email))
                .findFirst()
                .orElseThrow()
                .displayName();
    }

    @Test
    @DisplayName("The same Google account twice is one User, and both tokens carry the same sub")
    void returningUserIsTheSameUser() throws Exception {
        // given
        TestGoogleIdToken.Builder token = TestGoogleIdToken.token();

        // when
        Tokens first = AuthSupport.tokensOf(signIn(token, true), true);
        Tokens second = AuthSupport.tokensOf(signIn(token, true), true);

        // then
        assertThat(subjectOf(second)).isEqualTo(subjectOf(first));
        assertThat(users(token.email())).isEqualTo(1);
        assertThat(linkedAccounts(token.subject())).isEqualTo(1);
    }

    @Test
    @DisplayName(
            "A returning Google account whose Google email changed lands in the same User, whose email is unchanged")
    void changedGoogleEmailKeepsTheUser() throws Exception {
        // given
        TestGoogleIdToken.Builder before = TestGoogleIdToken.token();
        Tokens first = AuthSupport.tokensOf(signIn(before, true), true);
        TestGoogleIdToken.Builder after =
                TestGoogleIdToken.token().subject(before.subject()).email("renamed-" + before.email());

        // when
        Tokens second = AuthSupport.tokensOf(signIn(after, true), true);

        // then
        assertThat(subjectOf(second)).isEqualTo(subjectOf(first));
        assertThat(users(before.email())).isEqualTo(1);
        assertThat(users(after.email())).isZero();
    }

    @Test
    @DisplayName("A returning sign-in publishes no second UserRegisteredEvent")
    void returningUserPublishesNoEvent(ApplicationEvents events) throws Exception {
        // given
        TestGoogleIdToken.Builder token = TestGoogleIdToken.token();
        signIn(token, true);

        // when
        signIn(token, true);

        // then
        assertThat(events.stream(UserRegisteredEvent.class)
                        .filter(e -> e.email().equals(token.email())))
                .hasSize(1);
    }

    @Test
    @DisplayName("Two first-time sign-ins with the same sub at once create one User, and both succeed")
    void concurrentFirstSignInsCreateOneUser() throws Exception {
        // given
        TestGoogleIdToken.Builder token = TestGoogleIdToken.token();
        String idToken = token.build();
        int callers = 4;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(callers);
        try {
            List<Future<Integer>> results = new ArrayList<>();
            for (int i = 0; i < callers; i++) {
                Callable<Integer> call = () -> {
                    start.await();
                    return mvc.perform(google(idToken, true))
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
        assertThat(users(token.email())).isEqualTo(1);
        assertThat(linkedAccounts(token.subject())).isEqualTo(1);
    }

    @Test
    @DisplayName("A token for either configured client ID is accepted")
    void everyConfiguredClientIdIsAccepted() throws Exception {
        // when / then
        signIn(TestGoogleIdToken.token().audience(TestGoogleIdToken.WEB_CLIENT_ID), true);
        signIn(TestGoogleIdToken.token().audience(TestGoogleIdToken.MOBILE_CLIENT_ID), true);
    }

    @Test
    @DisplayName("The issuer may also be written without the scheme")
    void bareIssuerIsAccepted() throws Exception {
        // when / then
        signIn(TestGoogleIdToken.token().issuer("accounts.google.com"), true);
    }

    @Test
    @DisplayName(
            "A token signed by a key Google does not publish is 401 USER_GOOGLE_TOKEN_INVALID, and creates no User")
    void wrongSignature() throws Exception {
        assertRejected(TestGoogleIdToken.token().signedByOtherKey(), 401, "USER_GOOGLE_TOKEN_INVALID");
    }

    @Test
    @DisplayName("A token from another issuer is 401 USER_GOOGLE_TOKEN_INVALID, and creates no User")
    void wrongIssuer() throws Exception {
        assertRejected(
                TestGoogleIdToken.token().issuer("https://accounts.evil.example"), 401, "USER_GOOGLE_TOKEN_INVALID");
    }

    @Test
    @DisplayName("A token for a client ID outside the allowlist is 401 USER_GOOGLE_TOKEN_INVALID, and creates no User")
    void audienceNotAllowed() throws Exception {
        assertRejected(
                TestGoogleIdToken.token().audience("someone-elses.apps.googleusercontent.com"),
                401,
                "USER_GOOGLE_TOKEN_INVALID");
    }

    @Test
    @DisplayName("An expired token is 401 USER_GOOGLE_TOKEN_INVALID, and creates no User")
    void expiredToken() throws Exception {
        assertRejected(
                TestGoogleIdToken.token().expiresAt(TestInfrastructure.NOW.minus(Duration.ofMinutes(10))),
                401,
                "USER_GOOGLE_TOKEN_INVALID");
    }

    @Test
    @DisplayName("A string that is not a JWT is 401 USER_GOOGLE_TOKEN_INVALID")
    void malformedToken() throws Exception {
        // when / then
        mvc.perform(google("not-a-jwt", true))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("USER_GOOGLE_TOKEN_INVALID"));
    }

    @Test
    @DisplayName("An email Google has not verified is 403 USER_GOOGLE_EMAIL_NOT_VERIFIED, and creates no User")
    void unverifiedEmail() throws Exception {
        assertRejected(TestGoogleIdToken.token().emailVerified(false), 403, "USER_GOOGLE_EMAIL_NOT_VERIFIED");
    }

    @Test
    @DisplayName("A token with no email_verified claim is 403 USER_GOOGLE_EMAIL_NOT_VERIFIED")
    void missingEmailVerified() throws Exception {
        assertRejected(TestGoogleIdToken.token().emailVerified(null), 403, "USER_GOOGLE_EMAIL_NOT_VERIFIED");
    }

    @Test
    @DisplayName("email_verified sent as the text \"true\" counts as verified, and as \"false\" does not")
    void emailVerifiedAsText() throws Exception {
        // when / then
        signIn(TestGoogleIdToken.token().emailVerifiedAsText("true"), true);
        assertRejected(TestGoogleIdToken.token().emailVerifiedAsText("false"), 403, "USER_GOOGLE_EMAIL_NOT_VERIFIED");
    }

    @Test
    @DisplayName("A missing or blank idToken is 400 VALIDATION_FAILED naming idToken")
    void missingIdToken() throws Exception {
        // when / then
        for (String body : List.of("{}", "{\"idToken\":\"\"}", "{\"idToken\":\"   \"}")) {
            mvc.perform(post("/api/v1/auth/google")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.errors[*].field").value(hasItem("idToken")));
        }
    }

    @Test
    @DisplayName("A Google-only User's password login is the same 401 as an unknown email")
    void passwordLoginOfAGoogleUserLooksLikeAnUnknownEmail() throws Exception {
        // given
        TestGoogleIdToken.Builder token = TestGoogleIdToken.token();
        signIn(token, true);

        // when
        String googleOnly = mvc.perform(AuthSupport.loginRequest(token.email(), AuthSupport.PASSWORD, true))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("USER_INVALID_CREDENTIALS"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String unknown = mvc.perform(AuthSupport.loginRequest(AuthSupport.newEmail(), AuthSupport.PASSWORD, true))
                .andExpect(status().isUnauthorized())
                .andReturn()
                .getResponse()
                .getContentAsString();

        // then
        assertThat(googleOnly).isEqualTo(unknown);
        assertThat(db.failedLogins(token.email())).isZero();
    }

    @Test
    @DisplayName("An unknown sub whose email already belongs to a User is 409 USER_GOOGLE_ACCOUNT_CONFLICT for now")
    void emailOfAnExistingUserIsAConflictUntilLinkingExists() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        TestGoogleIdToken.Builder token = TestGoogleIdToken.token().email(email);

        // when / then
        mvc.perform(google(token.build(), true))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USER_GOOGLE_ACCOUNT_CONFLICT"));
        assertThat(linkedAccounts(token.subject())).isZero();
    }

    @Test
    @DisplayName("A suspended Google User is refused as at login: 403 USER_ACCOUNT_SUSPENDED, and no Session is opened")
    void suspendedUserIsRefused() throws Exception {
        // given
        TestGoogleIdToken.Builder token = TestGoogleIdToken.token();
        signIn(token, true);
        db.suspend(token.email());
        int sessionsBefore = db.sessionIds(token.email()).size();

        // when / then
        mvc.perform(google(token.build(), true))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("USER_ACCOUNT_SUSPENDED"));
        assertThat(db.sessionIds(token.email())).hasSize(sessionsBefore);
    }

    @Test
    @DisplayName(
            "A Google Session is in the sessions list with its user agent, and revoking it kills its refresh token")
    void googleSessionIsListedAndRevocable() throws Exception {
        // given
        TestGoogleIdToken.Builder token = TestGoogleIdToken.token();
        Tokens tokens = AuthSupport.tokensOf(
                mvc.perform(google(token.build(), true).header(HttpHeaders.USER_AGENT, "GoogleSignInIT/1.0"))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse(),
                true);
        String sessionId = IdentityDb.sessionIdOf(tokens.accessToken());

        // when / then
        mvc.perform(get("/api/v1/me/sessions").header(HttpHeaders.AUTHORIZATION, tokens.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(sessionId))
                .andExpect(jsonPath("$[0].userAgent").value("GoogleSignInIT/1.0"))
                .andExpect(jsonPath("$[0].current").value(true));
        mvc.perform(delete("/api/v1/me/sessions/" + sessionId).header(HttpHeaders.AUTHORIZATION, tokens.bearer()))
                .andExpect(status().isNoContent());
        mvc.perform(AuthSupport.mobileRefresh(tokens.refreshToken())).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("The Google Session refreshes like any other")
    void googleSessionRefreshes() throws Exception {
        // given
        Tokens tokens = AuthSupport.tokensOf(signIn(TestGoogleIdToken.token(), true), true);

        // when / then
        mvc.perform(AuthSupport.mobileRefresh(tokens.refreshToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshToken").isString())
                .andExpect(jsonPath("$.accessToken").isString());
    }

    @Test
    @DisplayName("A browser sign-in leaves the refresh token null in the body")
    void browserBodyHasNoRefreshToken() throws Exception {
        // when / then
        mvc.perform(google(TestGoogleIdToken.token().build(), false))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshToken").value(nullValue()));
    }
}
