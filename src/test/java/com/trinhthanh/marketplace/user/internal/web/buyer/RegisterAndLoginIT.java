package com.trinhthanh.marketplace.user.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nimbusds.jwt.SignedJWT;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import com.trinhthanh.marketplace.testsupport.TestJwt;
import com.trinhthanh.marketplace.user.UserRegisteredEvent;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;

/** Register and login (issue 01), seen from the API. */
@IntegrationTest
@AutoConfigureMockMvc
@RecordApplicationEvents
class RegisterAndLoginIT {

    private static final String PROBLEM_JSON = "application/problem+json";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;

    RegisterAndLoginIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
    }

    @Test
    @DisplayName(
            "A browser registers: 201, the access token in the body, the refresh token only in a strict cookie and null in the body")
    void registerAsBrowser() throws Exception {
        // when
        MockHttpServletResponse response = mvc.perform(
                        AuthSupport.registerRequest(AuthSupport.newEmail(), AuthSupport.PASSWORD, false))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isString())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.refreshToken").value(nullValue()))
                .andReturn()
                .getResponse();

        // then
        assertThat(response.getContentAsString()).doesNotContain(AuthSupport.cookieValue(response));
        assertThat(AuthSupport.setCookie(response))
                .startsWith("refresh_token=")
                .contains("HttpOnly")
                .contains("Secure")
                .contains("SameSite=Strict")
                .contains("Path=/api/v1/auth/refresh");
    }

    @Test
    @DisplayName("A mobile client registers: the refresh token is in the body and no cookie is set")
    void registerAsMobile() throws Exception {
        // when
        MockHttpServletResponse response = mvc.perform(
                        AuthSupport.registerRequest(AuthSupport.newEmail(), AuthSupport.PASSWORD, true))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.refreshToken").isString())
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
                .andReturn()
                .getResponse();

        // then
        assertThat(response.getContentAsString()).contains("accessToken");
    }

    @Test
    @DisplayName("Registering stores the email trimmed and lower-cased, a BUYER, and an Argon2id hash")
    void registerStoresTheAccount() throws Exception {
        // given
        String email = AuthSupport.newEmail();

        // when
        mvc.perform(AuthSupport.registerRequest(
                        "  " + email.toUpperCase(java.util.Locale.ROOT) + " ", AuthSupport.PASSWORD, true))
                .andExpect(status().isCreated());

        // then
        String id = jdbc.queryForObject("select id::text from identity.users where email = ?", String.class, email);
        assertThat(jdbc.queryForObject("select password_hash from identity.users where email = ?", String.class, email))
                .startsWith("{argon2}")
                .doesNotContain(AuthSupport.PASSWORD);
        assertThat(jdbc.queryForObject("select display_name from identity.users where email = ?", String.class, email))
                .isEqualTo("Test User");
        assertThat(jdbc.query(
                        "select role from identity.user_roles where user_id = ?::uuid",
                        (rs, row) -> rs.getString(1),
                        id))
                .containsExactly("BUYER");
        assertThat(jdbc.queryForObject(
                        "select created_at from identity.users where email = ?", java.sql.Timestamp.class, email))
                .isEqualTo(java.sql.Timestamp.from(TestInfrastructure.NOW));
    }

    @Test
    @DisplayName("Registering publishes UserRegisteredEvent with the user's ID, email and name, and no token")
    void registerPublishesTheEvent(ApplicationEvents events) throws Exception {
        // given
        String email = AuthSupport.newEmail();

        // when
        mvc.perform(AuthSupport.registerRequest(email, AuthSupport.PASSWORD, true))
                .andExpect(status().isCreated());

        // then
        List<UserRegisteredEvent> published = events.stream(UserRegisteredEvent.class)
                .filter(event -> event.email().equals(email))
                .toList();
        assertThat(published).hasSize(1);
        assertThat(published.get(0).displayName()).isEqualTo("Test User");
        assertThat(published.get(0).registeredAt()).isEqualTo(TestInfrastructure.NOW);
        assertThat(published.get(0).userId().value().toString())
                .isEqualTo(jdbc.queryForObject(
                        "select id::text from identity.users where email = ?", String.class, email));
    }

    @Test
    @DisplayName("A taken email is 409 USER_EMAIL_TAKEN, also when only the casing differs")
    void duplicateEmail() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        mvc.perform(AuthSupport.registerRequest(email, AuthSupport.PASSWORD, true))
                .andExpect(status().isCreated());

        // when / then
        for (String attempt : List.of(email, email.toUpperCase(java.util.Locale.ROOT), " " + email + " ")) {
            mvc.perform(AuthSupport.registerRequest(attempt, AuthSupport.PASSWORD, true))
                    .andExpect(status().isConflict())
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                    .andExpect(jsonPath("$.code").value("USER_EMAIL_TAKEN"));
        }
        assertThat(jdbc.queryForObject("select count(*) from identity.users where email = ?", Integer.class, email))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("Register validates the email, the password length (8 to 128) and the display name")
    void registerValidation() throws Exception {
        // when / then
        for (String body : List.of("""
                {"email":"not-an-email","password":"long enough pw","displayName":"A"}""", """
                {"email":"a@example.com","password":"short","displayName":"A"}""", """
                {"email":"a@example.com","password":"%s","displayName":"A"}""".formatted("x".repeat(129)), """
                {"email":"a@example.com","password":"long enough pw","displayName":" "}""", "{}")) {
            mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                                    "/api/v1/auth/register")
                            .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
    }

    @Test
    @DisplayName("The right credentials log in with 200, and the email is matched however it is cased")
    void login() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);

        // when / then
        mvc.perform(AuthSupport.loginRequest(email.toUpperCase(java.util.Locale.ROOT), AuthSupport.PASSWORD, false))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isString())
                .andExpect(jsonPath("$.refreshToken").value(nullValue()))
                .andExpect(header().exists(HttpHeaders.SET_COOKIE));
        mvc.perform(AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshToken").isString())
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
        assertThat(jdbc.queryForObject(
                        "select count(*) from identity.sessions where user_id = (select id from identity.users where email = ?)",
                        Integer.class,
                        email))
                .isEqualTo(3);
    }

    @Test
    @DisplayName("A wrong password and an unknown email both answer 401 USER_INVALID_CREDENTIALS")
    void invalidCredentials() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);

        // when / then
        for (String attempt : List.of(
                AuthSupport.loginJson(email, "the wrong password"),
                AuthSupport.loginJson(AuthSupport.newEmail(), AuthSupport.PASSWORD))) {
            mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/auth/login")
                            .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                            .content(attempt))
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                    .andExpect(jsonPath("$.code").value("USER_INVALID_CREDENTIALS"));
        }
    }

    @Test
    @DisplayName(
            "The access token is RS256 with a kid, lasts 15 minutes and has sub, roles, sid, iss, iat, exp and no PII")
    void accessTokenShape() throws Exception {
        // given
        String email = AuthSupport.newEmail();

        // when
        AuthSupport.Tokens tokens = AuthSupport.register(mvc, email, true);

        // then
        SignedJWT jwt = SignedJWT.parse(tokens.accessToken());
        assertThat(jwt.getHeader().getAlgorithm().getName()).isEqualTo("RS256");
        assertThat(jwt.getHeader().getKeyID()).isEqualTo(TestJwt.KID);
        Map<String, Object> claims = jwt.getJWTClaimsSet().getClaims();
        assertThat(claims).containsOnlyKeys("sub", "roles", "sid", "iss", "iat", "exp");
        assertThat(claims.get("roles")).isEqualTo(List.of("BUYER"));
        assertThat(claims.get("iss")).isEqualTo("marketplace");
        Instant issuedAt = jwt.getJWTClaimsSet().getIssueTime().toInstant();
        assertThat(jwt.getJWTClaimsSet().getExpirationTime().toInstant()).isEqualTo(issuedAt.plusSeconds(900));
        assertThat(claims.get("sub"))
                .isEqualTo(jdbc.queryForObject(
                        "select id::text from identity.users where email = ?", String.class, email));
        assertThat(claims.get("sid"))
                .isEqualTo(jdbc.queryForObject(
                        "select id::text from identity.sessions where user_id = ?::uuid",
                        String.class,
                        claims.get("sub")));
        assertThat(tokens.accessToken()).doesNotContain(email);
    }

    @Test
    @DisplayName("An access token from login is accepted on a /api/v1/me route")
    void loginTokenWorksOnMeRoutes() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        AuthSupport.Tokens tokens = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);

        // when / then
        mvc.perform(get("/api/v1/me/sessions").header(HttpHeaders.AUTHORIZATION, tokens.bearer()))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("A session stores the user agent and its times, and no IP address")
    void sessionStoresNoIp() throws Exception {
        // when
        mvc.perform(AuthSupport.registerRequest(AuthSupport.newEmail(), AuthSupport.PASSWORD, true)
                        .header(HttpHeaders.USER_AGENT, "TestAgent/1.0")
                        .with(request -> {
                            request.setRemoteAddr("203.0.113.9");
                            return request;
                        }))
                .andExpect(status().isCreated());

        // then
        List<String> columns = jdbc.query(
                "select column_name from information_schema.columns where table_schema = 'identity' and table_name = 'sessions'",
                (rs, row) -> rs.getString(1));
        assertThat(columns).contains("user_agent", "created_at", "last_used_at").noneMatch(name -> name.contains("ip"));
        assertThat(jdbc.queryForObject(
                        "select count(*) from identity.sessions where user_agent = 'TestAgent/1.0'", Integer.class))
                .isPositive();
    }

    @Test
    @DisplayName("A login opens its own Session that stores the user agent and its times")
    void loginSessionStoresItsFields() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);

        // when
        mvc.perform(AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true)
                        .header(HttpHeaders.USER_AGENT, "LoginAgent/2.0"))
                .andExpect(status().isOk());

        // then
        assertThat(jdbc.queryForObject(
                        "select count(*) from identity.sessions where user_agent = 'LoginAgent/2.0'"
                                + " and created_at is not null and last_used_at is not null"
                                + " and user_id = (select id from identity.users where email = ?)",
                        Integer.class,
                        email))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("A wrong password and an unknown email give the same 401 body")
    void sameBodyForWrongPasswordAndUnknownEmail() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);

        // when
        String wrongPassword = mvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/auth/login")
                                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                                .content(AuthSupport.loginJson(email, "the wrong password")))
                .andExpect(status().isUnauthorized())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String unknownEmail = mvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/auth/login")
                                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                                .content(AuthSupport.loginJson(AuthSupport.newEmail(), AuthSupport.PASSWORD)))
                .andExpect(status().isUnauthorized())
                .andReturn()
                .getResponse()
                .getContentAsString();

        // then
        assertThat(wrongPassword).isEqualTo(unknownEmail);
    }

    @Test
    @DisplayName(
            "A stale bearer token on login is ignored, so a client that always attaches its token can still log in")
    void loginIgnoresABearerToken() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);

        // when / then
        mvc.perform(AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer an.expired.token"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Other paths under /api/v1/auth are denied, and so are other methods")
    void otherAuthPathsAreDenied() throws Exception {
        // when / then
        mvc.perform(get("/api/v1/auth/login")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/auth/unknown")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Register enforces the field limits: email 254, password 128, display name 100 characters")
    void registerFieldLimits() throws Exception {
        // given
        String longEmail = "a".repeat(250) + "@b.co";
        String longName = "n".repeat(101);

        // when / then
        for (String body : List.of(AuthSupport.registerJson(longEmail, AuthSupport.PASSWORD), """
                {"email":"%s","password":"%s","displayName":"%s"}""".formatted(
                        AuthSupport.newEmail(), AuthSupport.PASSWORD, longName))) {
            mvc.perform(post("/api/v1/auth/register")
                            .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.errors").isNotEmpty());
        }
        mvc.perform(AuthSupport.registerRequest(AuthSupport.newEmail(), "x".repeat(128), true))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("Register keeps dots and plus-tags: two such addresses are two accounts")
    void dotsAndPlusTagsAreKept() throws Exception {
        // given
        String id = java.util.UUID.randomUUID().toString().replace("-", "");
        String plain = "first.last+" + id + "@example.com";
        String other = "firstlast+" + id + "@example.com";

        // when / then
        mvc.perform(AuthSupport.registerRequest(plain, AuthSupport.PASSWORD, true))
                .andExpect(status().isCreated());
        mvc.perform(AuthSupport.registerRequest(other, AuthSupport.PASSWORD, true))
                .andExpect(status().isCreated());
        assertThat(jdbc.queryForObject("select count(*) from identity.users where email = ?", Integer.class, plain))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("A user agent longer than 512 characters is stored truncated to 512")
    void userAgentIsTruncated() throws Exception {
        // given
        String email = AuthSupport.newEmail();

        // when
        mvc.perform(AuthSupport.registerRequest(email, AuthSupport.PASSWORD, true)
                        .header(HttpHeaders.USER_AGENT, "u".repeat(600)))
                .andExpect(status().isCreated());

        // then
        assertThat(jdbc.queryForObject(
                        "select length(user_agent) from identity.sessions where user_id = (select id from identity.users where email = ?)",
                        Integer.class,
                        email))
                .isEqualTo(512);
    }

    @Test
    @DisplayName("Two registrations of one email at the same moment: one is 201 and the other is 409")
    void racingRegistrations() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Callable<Integer> register = () -> mvc.perform(AuthSupport.registerRequest(email, AuthSupport.PASSWORD, true))
                .andReturn()
                .getResponse()
                .getStatus();

        // when
        List<Integer> statuses;
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            List<Future<Integer>> futures = pool.invokeAll(List.of(register, register));
            statuses = List.of(futures.get(0).get(), futures.get(1).get());
        }

        // then
        assertThat(statuses).containsExactlyInAnyOrder(201, 409);
        assertThat(jdbc.queryForObject("select count(*) from identity.users where email = ?", Integer.class, email))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("A signed-in caller who registers gets a second User and Session, and the first Session still works")
    void registerWhileSignedIn() throws Exception {
        // given
        AuthSupport.Tokens first = AuthSupport.registerMobile(mvc);

        // when
        AuthSupport.Tokens second = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        mvc.perform(AuthSupport.registerRequest(AuthSupport.newEmail(), AuthSupport.PASSWORD, true)
                        .header(HttpHeaders.AUTHORIZATION, first.bearer()))
                .andExpect(status().isCreated());

        // then
        assertThat(second.accessToken()).isNotEqualTo(first.accessToken());
        mvc.perform(get("/api/v1/me/sessions").header(HttpHeaders.AUTHORIZATION, first.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(AuthSupport.mobileRefresh(first.refreshToken())).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Paths and methods the auth chain doesn't serve are denied")
    void otherMethodsAreDenied() throws Exception {
        // when / then
        mvc.perform(get("/api/v1/auth/register")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/v1/auth/login")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/unknown")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/logout")).andExpect(status().isUnauthorized());
    }
}
