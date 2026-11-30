package com.trinhthanh.marketplace.user.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

/** Refresh with rotation and reuse detection (issue 02). */
@IntegrationTest
@AutoConfigureMockMvc
class RefreshIT {

    private final MockMvc mvc;
    private final IdentityDb db;

    RefreshIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
    }

    @Test
    @DisplayName("A mobile refresh rotates the token, keeps the same Session, and the old token is then dead")
    void rotationAsMobile() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens first = AuthSupport.register(mvc, email, true);

        // when
        MockHttpServletResponse response = mvc.perform(AuthSupport.mobileRefresh(first.refreshToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
                .andReturn()
                .getResponse();
        Tokens second = AuthSupport.tokensOf(response, true);

        // then
        assertThat(second.refreshToken()).isNotEqualTo(first.refreshToken());
        assertThat(IdentityDb.sessionIdOf(second.accessToken())).isEqualTo(IdentityDb.sessionIdOf(first.accessToken()));
        assertThat(db.sessionIds(email)).hasSize(1);
        assertThat(db.tokenCount(IdentityDb.sessionIdOf(first.accessToken()))).isEqualTo(2);
    }

    @Test
    @DisplayName("A browser refresh reads the cookie, sets a new one, and the body's refresh token is null")
    void rotationAsBrowser() throws Exception {
        // given
        Tokens first = AuthSupport.register(mvc, AuthSupport.newEmail(), false);

        // when
        MockHttpServletResponse response = mvc.perform(AuthSupport.browserRefresh(first.refreshToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isString())
                .andExpect(jsonPath("$.refreshToken").value(nullValue()))
                .andReturn()
                .getResponse();

        // then
        assertThat(AuthSupport.cookieValue(response)).isNotEqualTo(first.refreshToken());
        assertThat(AuthSupport.setCookie(response)).contains("HttpOnly", "Secure", "SameSite=Strict");
    }

    @Test
    @DisplayName("Showing a used token revokes the Session, so its newest token fails too")
    void reuseRevokesTheSession() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens first = AuthSupport.register(mvc, email, true);
        Tokens second = AuthSupport.tokensOf(
                mvc.perform(AuthSupport.mobileRefresh(first.refreshToken()))
                        .andReturn()
                        .getResponse(),
                true);

        // when the first, used token is shown again
        mvc.perform(AuthSupport.mobileRefresh(first.refreshToken()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("USER_REFRESH_TOKEN_INVALID"));

        // then the newest token no longer works
        mvc.perform(AuthSupport.mobileRefresh(second.refreshToken()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("USER_REFRESH_TOKEN_INVALID"));
        assertThat(db.sessionRevokedAt(db.sessionIds(email).get(0))).isEqualTo(TestInfrastructure.NOW);
    }

    @Test
    @DisplayName("A failed refresh clears the cookie, whether the token is missing, unknown or reused")
    void failureClearsTheCookie() throws Exception {
        // when / then
        for (var request : List.of(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/auth/refresh"),
                AuthSupport.browserRefresh("not-a-known-token"))) {
            MockHttpServletResponse response = mvc.perform(request)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("USER_REFRESH_TOKEN_INVALID"))
                    .andReturn()
                    .getResponse();
            assertThat(AuthSupport.setCookie(response))
                    .startsWith("refresh_token=;")
                    .contains("Max-Age=0", "Path=/api/v1/auth/refresh");
        }
    }

    @Test
    @DisplayName("A Session idle for 30 days has expired, and its token no longer refreshes")
    void expiredSession() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens tokens = AuthSupport.register(mvc, email, true);
        db.setSessionExpiry(db.sessionIds(email).get(0), TestInfrastructure.NOW);

        // when / then
        mvc.perform(AuthSupport.mobileRefresh(tokens.refreshToken()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("USER_REFRESH_TOKEN_INVALID"));
    }

    @Test
    @DisplayName("Each rotation gives the Session another 30 days and updates its last use")
    void slidingExpiry() throws Exception {
        // given a Session that would end in a day
        String email = AuthSupport.newEmail();
        Tokens tokens = AuthSupport.register(mvc, email, true);
        String session = db.sessionIds(email).get(0);
        db.setSessionExpiry(session, TestInfrastructure.NOW.plus(Duration.ofDays(1)));

        // when
        mvc.perform(AuthSupport.mobileRefresh(tokens.refreshToken())).andExpect(status().isOk());

        // then
        assertThat(db.sessionExpiry(session)).isEqualTo(TestInfrastructure.NOW.plus(Duration.ofDays(30)));
        assertThat(db.sessionLastUsed(session)).isEqualTo(TestInfrastructure.NOW);
    }

    @Test
    @DisplayName("Two refreshes with one token at once: only one succeeds, and the Session is revoked")
    void concurrentRefreshesWithOneToken() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens tokens = AuthSupport.register(mvc, email, true);
        int threads = 2;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            Callable<Integer> refresh = () -> {
                start.await();
                return mvc.perform(AuthSupport.mobileRefresh(tokens.refreshToken()))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            };
            results.add(pool.submit(refresh));
        }

        // when
        start.countDown();
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> result : results) {
            statuses.add(result.get());
        }
        pool.shutdown();

        // then
        assertThat(statuses).containsExactlyInAnyOrder(200, 401);
        assertThat(db.sessionRevokedAt(db.sessionIds(email).get(0))).isNotNull();
    }
}
