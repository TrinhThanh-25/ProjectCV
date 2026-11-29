package com.example.demo.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.auth.dto.request.ChangePasswordRequest;
import com.example.demo.auth.dto.request.RegisterRequest;
import com.example.demo.auth.dto.response.TokenResponse;
import com.example.demo.auth.service.AuthService;
import com.example.demo.config.ApiIntegrationSupport;
import jakarta.servlet.http.Cookie;
import java.sql.Timestamp;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;

class RefreshTokenControllerIT extends ApiIntegrationSupport {
    @Autowired
    AuthService authService;

    @Test
    void refreshAccessToken_shouldRotateBothCookiesDespiteInvalidAccessCookie() throws Exception {
        TokenResponse original = register();

        MockHttpServletResponse response = mvc.perform(withCsrf(post("/api/auth/refresh"))
                .cookie(new Cookie("access_token", "expired-or-invalid"), refreshCookie(original)))
            .andExpect(status().isNoContent())
            .andExpect(content().string(""))
            .andExpect(cookie().httpOnly("access_token", true))
            .andExpect(cookie().httpOnly("refresh_token", true))
            .andExpect(cookie().path("refresh_token", "/api/auth"))
            .andReturn().getResponse();

        assertThat(response.getCookie("refresh_token").getValue()).isNotEqualTo(original.getRefreshToken());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refresh_tokens WHERE used_at IS NOT NULL", Long.class))
            .isEqualTo(1L);
        mvc.perform(get("/api/me").cookie(response.getCookie("access_token")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.username").value("refresh-api"));
    }

    @Test
    void refreshAccessToken_shouldReturnUnauthorizedAndPersistFamilyRevocation_whenTokenIsReused() throws Exception {
        TokenResponse original = register();
        MockHttpServletResponse rotated = mvc.perform(withCsrf(post("/api/auth/refresh"))
                .cookie(refreshCookie(original)))
            .andExpect(status().isNoContent()).andReturn().getResponse();

        mvc.perform(withCsrf(post("/api/auth/refresh")).cookie(refreshCookie(original)))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.message").value("Refresh token is invalid or expired"))
            .andExpect(cookie().maxAge("access_token", 0))
            .andExpect(cookie().maxAge("refresh_token", 0));

        assertThat(jdbc.queryForObject("SELECT revoked_at FROM refresh_sessions", Timestamp.class)).isNotNull();
        mvc.perform(withCsrf(post("/api/auth/refresh")).cookie(rotated.getCookie("refresh_token")))
            .andExpect(status().isUnauthorized());
        // Access JWT revocation is explicitly outside this feature's scope.
        mvc.perform(get("/api/me").cookie(rotated.getCookie("access_token")))
            .andExpect(status().isOk());
    }

    @ParameterizedTest(name = "missing CSRF on {0}")
    @ValueSource(strings = { "/api/auth/refresh", "/api/auth/logout" })
    void refreshSessionMutation_shouldRejectMissingCsrfWithoutChangingSession(String path) throws Exception {
        TokenResponse tokens = register();

        mvc.perform(post(path).cookie(refreshCookie(tokens))).andExpect(status().isForbidden());

        assertThat(jdbc.queryForObject("SELECT revoked_at FROM refresh_sessions", Timestamp.class)).isNull();
        assertThat(jdbc.queryForObject("SELECT used_at FROM refresh_tokens", Timestamp.class)).isNull();
    }

    @Test
    void refreshAccessToken_shouldReturnUnauthorizedAndClearCookies_whenRefreshCookieIsMissing() throws Exception {
        mvc.perform(withCsrf(post("/api/auth/refresh")))
            .andExpect(status().isUnauthorized())
            .andExpect(cookie().maxAge("access_token", 0))
            .andExpect(cookie().maxAge("refresh_token", 0));
    }

    @ParameterizedTest(name = "invalid refresh credential={0}")
    @ValueSource(strings = { "malformed", "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA" })
    void refreshAccessToken_shouldReturnUnauthorizedWithoutCreatingSession_whenCredentialIsInvalid(String rawToken)
        throws Exception {
        mvc.perform(withCsrf(post("/api/auth/refresh")).cookie(new Cookie("refresh_token", rawToken)))
            .andExpect(status().isUnauthorized())
            .andExpect(cookie().maxAge("refresh_token", 0));

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refresh_sessions", Long.class)).isZero();
    }

    @Test
    void logout_shouldRevokeCurrentSessionAndClearCookiesWithoutRevokingAccessJwt() throws Exception {
        TokenResponse tokens = register();

        mvc.perform(withCsrf(post("/api/auth/logout")).cookie(refreshCookie(tokens)))
            .andExpect(status().isNoContent())
            .andExpect(cookie().maxAge("access_token", 0))
            .andExpect(cookie().maxAge("refresh_token", 0));

        assertThat(jdbc.queryForObject("SELECT revoked_at FROM refresh_sessions", Timestamp.class)).isNotNull();
        mvc.perform(withCsrf(post("/api/auth/refresh")).cookie(refreshCookie(tokens)))
            .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me").cookie(new Cookie("access_token", tokens.getAccessToken())))
            .andExpect(status().isOk());
    }

    @Test
    void changePassword_shouldPreserveRefreshSession() throws Exception {
        TokenResponse tokens = register();
        ChangePasswordRequest request = new ChangePasswordRequest();
        request.setCurrentPassword("Password123!");
        request.setNewPassword("NewPassword123!");

        mvc.perform(withCsrf(put("/api/auth/password"))
                .cookie(new Cookie("access_token", tokens.getAccessToken()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isNoContent());

        assertThat(jdbc.queryForObject("SELECT revoked_at FROM refresh_sessions", Timestamp.class)).isNull();
        mvc.perform(withCsrf(post("/api/auth/refresh")).cookie(refreshCookie(tokens)))
            .andExpect(status().isNoContent());
    }

    @Test
    void logoutOthers_shouldPreserveCurrentAndOtherUsersSessions() throws Exception {
        TokenResponse current = register();
        TokenResponse other = login("refresh-api");
        TokenResponse stranger = register("stranger-api");

        mvc.perform(withCsrf(post("/api/auth/logout-others"))
                .cookie(new Cookie("access_token", current.getAccessToken()), refreshCookie(current)))
            .andExpect(status().isNoContent());

        mvc.perform(withCsrf(post("/api/auth/refresh")).cookie(refreshCookie(current)))
            .andExpect(status().isNoContent());
        mvc.perform(withCsrf(post("/api/auth/refresh")).cookie(refreshCookie(other)))
            .andExpect(status().isUnauthorized());
        mvc.perform(withCsrf(post("/api/auth/refresh")).cookie(refreshCookie(stranger)))
            .andExpect(status().isNoContent());
    }

    @Test
    void logoutOthers_shouldRejectMissingOrForeignRefreshCookieWithoutRevocation() throws Exception {
        TokenResponse current = register();
        TokenResponse stranger = register("stranger-api");
        mvc.perform(withCsrf(post("/api/auth/logout-others"))
                .cookie(new Cookie("access_token", current.getAccessToken())))
            .andExpect(status().isUnauthorized());
        mvc.perform(withCsrf(post("/api/auth/logout-others"))
                .cookie(new Cookie("access_token", current.getAccessToken()), refreshCookie(stranger)))
            .andExpect(status().isUnauthorized());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refresh_sessions WHERE revoked_at IS NOT NULL", Long.class))
            .isZero();
    }

    @Test
    void logoutOthers_shouldRejectConsumedRefreshCookieWithoutRevokingOtherSessions() throws Exception {
        TokenResponse current = register();
        login("refresh-api");
        mvc.perform(withCsrf(post("/api/auth/refresh")).cookie(refreshCookie(current)))
            .andExpect(status().isNoContent());
        mvc.perform(withCsrf(post("/api/auth/logout-others"))
                .cookie(new Cookie("access_token", current.getAccessToken()), refreshCookie(current)))
            .andExpect(status().isUnauthorized());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refresh_sessions WHERE revoked_at IS NOT NULL", Long.class))
            .isZero();
    }

    @Test
    void logoutSession_shouldRevokeOnlyOwnedTargetAndBeIdempotent() throws Exception {
        TokenResponse current = register();
        TokenResponse target = login("refresh-api");
        UUID targetId = jdbc.queryForObject("SELECT id FROM refresh_sessions ORDER BY created_at DESC LIMIT 1", UUID.class);

        for (int attempt = 0; attempt < 2; attempt++) {
            mvc.perform(withCsrf(delete("/api/auth/sessions/{id}", targetId))
                    .cookie(new Cookie("access_token", current.getAccessToken())))
                .andExpect(status().isNoContent());
        }
        mvc.perform(withCsrf(post("/api/auth/refresh")).cookie(refreshCookie(target)))
            .andExpect(status().isUnauthorized());
        mvc.perform(withCsrf(post("/api/auth/refresh")).cookie(refreshCookie(current)))
            .andExpect(status().isNoContent());
    }

    @Test
    void logoutSession_shouldAllowRevokingCurrentSession() throws Exception {
        TokenResponse current = register();
        UUID id = jdbc.queryForObject("SELECT id FROM refresh_sessions", UUID.class);
        mvc.perform(withCsrf(delete("/api/auth/sessions/{id}", id))
                .cookie(new Cookie("access_token", current.getAccessToken())))
            .andExpect(status().isNoContent());
        mvc.perform(withCsrf(post("/api/auth/refresh")).cookie(refreshCookie(current)))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutSession_shouldHideMissingAndForeignSessions() throws Exception {
        TokenResponse current = register();
        register("stranger-api");
        UUID foreignId = jdbc.queryForObject("SELECT id FROM refresh_sessions ORDER BY created_at DESC LIMIT 1", UUID.class);
        for (UUID id : new UUID[] { foreignId, UUID.randomUUID() }) {
            mvc.perform(withCsrf(delete("/api/auth/sessions/{id}", id))
                    .cookie(new Cookie("access_token", current.getAccessToken())))
                .andExpect(status().isNotFound());
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refresh_sessions WHERE revoked_at IS NOT NULL", Long.class))
            .isZero();
    }

    @Test
    void sessionLogoutEndpoints_shouldRequireAuthenticationAndCsrf() throws Exception {
        TokenResponse current = register();
        UUID id = jdbc.queryForObject("SELECT id FROM refresh_sessions", UUID.class);
        for (var request : java.util.List.of(post("/api/auth/logout-others"), delete("/api/auth/sessions/{id}", id))) {
            mvc.perform(withCsrf(request)).andExpect(status().isUnauthorized());
        }
        for (var request : java.util.List.of(post("/api/auth/logout-others"), delete("/api/auth/sessions/{id}", id))) {
            mvc.perform(request.cookie(new Cookie("access_token", current.getAccessToken()), refreshCookie(current)))
                .andExpect(status().isForbidden());
        }
        assertThat(jdbc.queryForObject("SELECT revoked_at FROM refresh_sessions", Timestamp.class)).isNull();
    }

    @Test
    void getSessions_shouldPageOnlyActiveOwnedSessionsAndMarkCurrentWithoutExposingCredentials() throws Exception {
        TokenResponse current = register();
        TokenResponse other = login("refresh-api");
        register("stranger-api");
        UUID oldId = jdbc.queryForObject(
            "SELECT id FROM refresh_sessions WHERE user_id=(SELECT id FROM users WHERE username='refresh-api') ORDER BY created_at DESC LIMIT 1",
            UUID.class);
        mvc.perform(get("/api/auth/sessions").param("size", "1").param("sort", "createdAt,asc")
                .cookie(new Cookie("access_token", current.getAccessToken()), refreshCookie(current)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(2))
            .andExpect(jsonPath("$.content.length()").value(1))
            .andExpect(jsonPath("$.content[0].current").value(true))
            .andExpect(jsonPath("$.content[0].id").isNotEmpty())
            .andExpect(jsonPath("$.content[0].createdAt").isNotEmpty())
            .andExpect(jsonPath("$.content[0].expiresAt").isNotEmpty())
            .andExpect(jsonPath("$.content[0].tokenHash").doesNotExist())
            .andExpect(jsonPath("$.content[0].refreshToken").doesNotExist());
        authService.logout(other.getRefreshToken());
        mvc.perform(get("/api/auth/sessions")
                .cookie(new Cookie("access_token", current.getAccessToken()), refreshCookie(current)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        jdbc.update("UPDATE refresh_sessions SET revoked_at=NULL, created_at=NOW()-INTERVAL '2 days', expires_at=NOW()-INTERVAL '1 day' WHERE id=?", oldId);
        mvc.perform(get("/api/auth/sessions")
                .cookie(new Cookie("access_token", current.getAccessToken()), refreshCookie(current)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void getSessions_shouldRequireMatchingLiveCredentialsAndValidatePagination() throws Exception {
        TokenResponse current = register();
        TokenResponse foreign = register("stranger-api");
        mvc.perform(get("/api/auth/sessions").cookie(refreshCookie(current)))
            .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/sessions").cookie(new Cookie("access_token", current.getAccessToken())))
            .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/sessions")
                .cookie(new Cookie("access_token", current.getAccessToken()), refreshCookie(foreign)))
            .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/sessions").param("size", "101")
                .cookie(new Cookie("access_token", current.getAccessToken()), refreshCookie(current)))
            .andExpect(status().isBadRequest());
        mvc.perform(get("/api/auth/sessions").param("sort", "tokenHash,asc")
                .cookie(new Cookie("access_token", current.getAccessToken()), refreshCookie(current)))
            .andExpect(status().isBadRequest());
        authService.refresh(current.getRefreshToken());
        mvc.perform(get("/api/auth/sessions")
                .cookie(new Cookie("access_token", current.getAccessToken()), refreshCookie(current)))
            .andExpect(status().isUnauthorized());
    }

    private TokenResponse login(String username) {
        RegisterRequest request = new RegisterRequest();
        request.setUsername(username);
        request.setPassword("Password123!");
        return authService.login(request);
    }

    private TokenResponse register() {
        users.role();
        return register("refresh-api");
    }

    private TokenResponse register(String username) {
        RegisterRequest request = new RegisterRequest();
        request.setUsername(username);
        request.setPassword("Password123!");
        return authService.register(request);
    }

    private Cookie refreshCookie(TokenResponse tokens) {
        return new Cookie("refresh_token", tokens.getRefreshToken());
    }
}
