package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.QueryCounter;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

/** Logout and the sessions list (issue 05). */
@IntegrationTest
@AutoConfigureMockMvc
class SessionsIT {

    private final MockMvc mvc;
    private final IdentityDb db;

    SessionsIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
    }

    private int refreshStatus(Tokens tokens) throws Exception {
        return mvc.perform(AuthSupport.mobileRefresh(tokens.refreshToken()))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    @Test
    @DisplayName("The list shows the caller's active Sessions with id, times, user agent, and which one is current")
    void listsSessions() throws Exception {
        // given two sign-ins by one user
        String email = AuthSupport.newEmail();
        AuthSupport.register(mvc, email, true);
        Tokens second = AuthSupport.tokensOf(
                mvc.perform(AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true)
                                .header(HttpHeaders.USER_AGENT, "Phone/2"))
                        .andReturn()
                        .getResponse(),
                true);

        // when / then
        mvc.perform(get("/api/v1/me/sessions").header(HttpHeaders.AUTHORIZATION, second.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.current == true)].userAgent").value("Phone/2"))
                .andExpect(jsonPath("$[?(@.current == true)].id").value(IdentityDb.sessionIdOf(second.accessToken())))
                .andExpect(jsonPath("$[0].createdAt").isString())
                .andExpect(jsonPath("$[0].lastUsedAt").isString())
                .andExpect(jsonPath("$[0].ip").doesNotExist());
    }

    @Test
    @DisplayName("Logout revokes only the current Session, clears the cookie, and the access token lives on")
    void logout() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens first = AuthSupport.register(mvc, email, true);
        Tokens other = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);

        // when
        MockHttpServletResponse response = mvc.perform(
                        post("/api/v1/auth/logout").header(HttpHeaders.AUTHORIZATION, first.bearer()))
                .andExpect(status().isNoContent())
                .andReturn()
                .getResponse();

        // then
        assertThat(AuthSupport.setCookie(response)).contains("Max-Age=0");
        assertThat(refreshStatus(first)).isEqualTo(401);
        assertThat(refreshStatus(other)).isEqualTo(200);
        mvc.perform(get("/api/v1/me/sessions").header(HttpHeaders.AUTHORIZATION, first.bearer()))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Logout needs an access token")
    void logoutNeedsAToken() throws Exception {
        // when / then
        mvc.perform(post("/api/v1/auth/logout"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    @DisplayName("Revoking another Session of one's own signs that one out and keeps the current one")
    void revokeAnother() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens first = AuthSupport.register(mvc, email, true);
        Tokens other = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);

        // when
        MockHttpServletResponse response = mvc.perform(
                        delete("/api/v1/me/sessions/" + IdentityDb.sessionIdOf(other.accessToken()))
                                .header(HttpHeaders.AUTHORIZATION, first.bearer()))
                .andExpect(status().isNoContent())
                .andReturn()
                .getResponse();

        // then
        assertThat(AuthSupport.setCookie(response)).isNull();
        assertThat(refreshStatus(other)).isEqualTo(401);
        assertThat(refreshStatus(first)).isEqualTo(200);
    }

    @Test
    @DisplayName("Revoking the current Session acts as logout and clears the cookie")
    void revokeCurrent() throws Exception {
        // given
        Tokens tokens = AuthSupport.registerMobile(mvc);

        // when
        MockHttpServletResponse response = mvc.perform(
                        delete("/api/v1/me/sessions/" + IdentityDb.sessionIdOf(tokens.accessToken()))
                                .header(HttpHeaders.AUTHORIZATION, tokens.bearer()))
                .andExpect(status().isNoContent())
                .andReturn()
                .getResponse();

        // then
        assertThat(AuthSupport.setCookie(response)).contains("Max-Age=0");
        assertThat(refreshStatus(tokens)).isEqualTo(401);
    }

    @Test
    @DisplayName("A Session that is unknown, or another user's, is 404 IDENTITY_SESSION_NOT_FOUND, and stays untouched")
    void ownershipIsEnforced() throws Exception {
        // given user A and user B, each with a Session
        Tokens a = AuthSupport.registerMobile(mvc);
        Tokens b = AuthSupport.registerMobile(mvc);
        String bSession = IdentityDb.sessionIdOf(b.accessToken());

        // when / then A cannot revoke B's Session, and an unknown one is the same 404
        for (String id : new String[] {bSession, UUID.randomUUID().toString()}) {
            mvc.perform(delete("/api/v1/me/sessions/" + id).header(HttpHeaders.AUTHORIZATION, a.bearer()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("IDENTITY_SESSION_NOT_FOUND"));
        }
        assertThat(refreshStatus(b)).isEqualTo(200);
        // and A's list does not show B's Session
        mvc.perform(get("/api/v1/me/sessions").header(HttpHeaders.AUTHORIZATION, a.bearer()))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(IdentityDb.sessionIdOf(a.accessToken())));
    }

    @Test
    @DisplayName("Revoking the others keeps the current Session and signs every other one out")
    void revokeOthers() throws Exception {
        // given three sign-ins
        String email = AuthSupport.newEmail();
        Tokens current = AuthSupport.register(mvc, email, true);
        Tokens second = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
        Tokens third = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);

        // when
        mvc.perform(delete("/api/v1/me/sessions").header(HttpHeaders.AUTHORIZATION, current.bearer()))
                .andExpect(status().isNoContent())
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));

        // then
        assertThat(refreshStatus(second)).isEqualTo(401);
        assertThat(refreshStatus(third)).isEqualTo(401);
        assertThat(refreshStatus(current)).isEqualTo(200);
        mvc.perform(get("/api/v1/me/sessions").header(HttpHeaders.AUTHORIZATION, current.bearer()))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    @DisplayName("A Session that has expired is not in the list")
    void expiredSessionIsNotListed() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens old = AuthSupport.register(mvc, email, true);
        Tokens fresh = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
        db.setSessionExpiry(
                IdentityDb.sessionIdOf(old.accessToken()),
                com.trinhthanh.marketplace.testsupport.TestInfrastructure.NOW);

        // when / then
        mvc.perform(get("/api/v1/me/sessions").header(HttpHeaders.AUTHORIZATION, fresh.bearer()))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(IdentityDb.sessionIdOf(fresh.accessToken())));
    }

    @Test
    @DisplayName("The list runs the same statements for 1 Session as for 6 (N+1 guard)")
    void listQueryCountDoesNotGrowWithRows() throws Exception {
        // given one User with 1 Session and another with 6
        Tokens one = AuthSupport.registerMobile(mvc);
        String email = AuthSupport.newEmail();
        Tokens many = AuthSupport.register(mvc, email, true);
        for (int i = 0; i < 5; i++) {
            many = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
        }
        Tokens last = many;

        // when each list is read
        int forOne = QueryCounter.count(
                () -> mvc.perform(get("/api/v1/me/sessions").header(HttpHeaders.AUTHORIZATION, one.bearer()))
                        .andExpect(jsonPath("$.length()").value(1)));
        int forMany = QueryCounter.count(
                () -> mvc.perform(get("/api/v1/me/sessions").header(HttpHeaders.AUTHORIZATION, last.bearer()))
                        .andExpect(jsonPath("$.length()").value(6)));

        // then the statements do not depend on the number of rows
        assertThat(forMany).isEqualTo(forOne);
    }
}
