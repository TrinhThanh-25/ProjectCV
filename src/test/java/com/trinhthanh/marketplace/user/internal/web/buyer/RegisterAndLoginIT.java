package com.trinhthanh.marketplace.user.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
    @DisplayName("A browser registers: 201, the access token in the body, the refresh token only in a strict cookie")
    void registerAsBrowser() throws Exception {
        // when
        MockHttpServletResponse response = mvc.perform(
                        AuthSupport.registerRequest(AuthSupport.newEmail(), AuthSupport.PASSWORD, false))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isString())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andReturn()
                .getResponse();

        // then
        assertThat(response.getContentAsString()).doesNotContain("refreshToken");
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
                        "select role from identity.user_role where user_id = ?::uuid",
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
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(header().exists(HttpHeaders.SET_COOKIE));
        mvc.perform(AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshToken").isString())
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
        assertThat(jdbc.queryForObject(
                        "select count(*) from identity.session where user_id = (select id from identity.users where email = ?)",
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
                        "select id::text from identity.session where user_id = ?::uuid",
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
                "select column_name from information_schema.columns where table_schema = 'identity' and table_name = 'session'",
                (rs, row) -> rs.getString(1));
        assertThat(columns).contains("user_agent", "created_at", "last_used_at").noneMatch(name -> name.contains("ip"));
        assertThat(jdbc.queryForObject(
                        "select count(*) from identity.session where user_agent = 'TestAgent/1.0'", Integer.class))
                .isPositive();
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
}
