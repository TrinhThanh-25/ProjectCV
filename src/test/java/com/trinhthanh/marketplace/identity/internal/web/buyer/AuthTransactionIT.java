package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.trinhthanh.marketplace.identity.internal.repository.RefreshTokenRepository;
import com.trinhthanh.marketplace.identity.internal.repository.SessionRepository;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Audit tests (auth-concurrency-audit): failure injection inside multi-step operations. The spies on the repositories
 * only throw at one call; the real services and their real transaction boundaries run. Covers REG-15/16, TX-01/02/06/07,
 * PWD-16/TX-08, REF-24/25/TX-09/10, EVT-P05/REG-17 (no committed registration, no event publication left).
 */
@IntegrationTest
@AutoConfigureMockMvc
class AuthTransactionIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final JdbcTemplate jdbc;

    @MockitoSpyBean
    RefreshTokenRepository tokenRepository;

    @MockitoSpyBean
    SessionRepository sessionRepository;

    AuthTransactionIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
    }

    /** The status, with an unhandled exception counting as 500 (MockMvc rethrows it). */
    private int status(MockHttpServletRequestBuilder request) throws Exception {
        try {
            return mvc.perform(request).andReturn().getResponse().getStatus();
        } catch (jakarta.servlet.ServletException e) {
            return 500;
        }
    }

    private int count(String sql, Object... args) {
        Integer n = jdbc.queryForObject(sql, Integer.class, args);
        return n == null ? 0 : n;
    }

    private static DataAccessResourceFailureException boom() {
        return new DataAccessResourceFailureException("injected");
    }

    @Test
    @DisplayName(
            "REG-15/16, TX-06/07, EVT-P05: a failure issuing the first refresh token rolls back User, role, Session and event")
    void registrationFailureLeavesNothing() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        doThrow(boom()).when(tokenRepository).save(any());

        // when
        int status = status(AuthSupport.registerRequest(email, AuthSupport.PASSWORD, true));

        // then
        assertThat(status).isEqualTo(500);
        assertThat(count("select count(*) from users where email = ?", email)).isZero();
        assertThat(count("select count(*) from sessions")).isZero();
        assertThat(count("select count(*) from user_roles")).isZero();
        assertThat(count("select count(*) from event_publication")).isZero();
        assertThat(count("select count(*) from recipients where email = ?", email))
                .isZero();
    }

    @Test
    @DisplayName("PWD-16, TX-08: a failure revoking the other Sessions rolls the new password back")
    void passwordChangeFailureKeepsTheOldPassword() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens caller = AuthSupport.register(mvc, email, true);
        Tokens other = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
        doThrow(boom()).when(sessionRepository).revokeAllExcept(any(), any(), any());

        // when
        int status = status(post("/api/v1/me/password")
                .header(HttpHeaders.AUTHORIZATION, caller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"currentPassword":"%s","newPassword":"a brand new passphrase"}""".formatted(AuthSupport.PASSWORD)));

        // then the old password still signs in, the new one does not, and the other Session still refreshes
        assertThat(status).isEqualTo(500);
        org.mockito.Mockito.reset(sessionRepository);
        assertThat(status(AuthSupport.loginRequest(email, "a brand new passphrase", true)))
                .isEqualTo(401);
        assertThat(status(AuthSupport.loginRequest(email, AuthSupport.PASSWORD, true)))
                .isEqualTo(200);
        assertThat(status(AuthSupport.mobileRefresh(other.refreshToken()))).isEqualTo(200);
    }

    @Test
    @DisplayName(
            "REF-24/25, TX-09/10: a failure after the old token is marked used and before the replacement is issued rolls the rotation back")
    void refreshFailureDoesNotConsumeTheToken() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens tokens = AuthSupport.register(mvc, email, true);
        String sessionId = db.sessionIds(email).get(0);
        var before = db.sessionExpiry(sessionId);
        doThrow(boom()).when(tokenRepository).save(any());

        // when the replacement token cannot be saved
        int failed = status(AuthSupport.mobileRefresh(tokens.refreshToken()));
        org.mockito.Mockito.reset(tokenRepository);

        // then nothing was consumed: no used token, no extra token, expiry unchanged, and the same token still rotates
        assertThat(failed).isEqualTo(500);
        assertThat(count("select count(*) from refresh_tokens where used_at is not null"))
                .isZero();
        assertThat(db.tokenCount(sessionId)).isEqualTo(1);
        assertThat(db.sessionExpiry(sessionId)).isEqualTo(before);
        assertThat(db.sessionRevokedAt(sessionId)).isNull();
        assertThat(status(AuthSupport.mobileRefresh(tokens.refreshToken()))).isEqualTo(200);
    }
}
