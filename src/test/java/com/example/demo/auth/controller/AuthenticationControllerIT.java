package com.example.demo.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.auth.dto.request.ChangePasswordRequest;
import com.example.demo.auth.dto.request.LoginRequest;
import com.example.demo.auth.dto.request.RegisterRequest;
import com.example.demo.config.ApiIntegrationSupport;
import com.example.demo.fixture.auth.AuthFixtures;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

class AuthenticationControllerIT extends ApiIntegrationSupport {

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    JwtDecoder jwtDecoder;

    @Test
    void register_shouldCommitUserAndCartAndIssueUsableHttpOnlyCookie() throws Exception {
        users.role();
        RegisterRequest request = registration();

        MockHttpServletResponse response = mvc
            .perform(
                withCsrf(post("/api/auth/register")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request))
            )
            .andExpect(status().isCreated())
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(cookie().httpOnly("access_token", true))
            .andExpect(cookie().httpOnly("refresh_token", true))
            .andExpect(cookie().path("refresh_token", "/api/auth"))
            .andReturn()
            .getResponse();

        Cookie token = response.getCookie("access_token");
        Jwt jwt = jwtDecoder.decode(token.getValue());
        Long userId = Long.valueOf(jwt.getClaim("userId").toString());
        assertThat(jwt.getSubject()).isEqualTo(request.getUsername());
        assertThat(
            jdbc.queryForObject("SELECT COUNT(*) FROM carts WHERE user_id=?", Integer.class, userId)
        ).isEqualTo(1);
        assertThat(
            passwordEncoder.matches(
                request.getPassword(),
                jdbc.queryForObject("SELECT password FROM users WHERE id=?", String.class, userId)
            )
        ).isTrue();

        mvc.perform(get("/api/me").cookie(token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(userId));
    }

    @Test
    void register_shouldReturnConflictWithoutCreatingDuplicateUser_whenUsernameExists()
        throws Exception {
        Long id = users.user();
        RegisterRequest request = registration();
        request.setUsername(
            jdbc.queryForObject("SELECT username FROM users WHERE id=?", String.class, id)
        );

        mvc.perform(
            withCsrf(post("/api/auth/register")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        ).andExpect(status().isConflict());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM carts", Integer.class)).isZero();
    }

    @ParameterizedTest(name = "registration password={0}")
    @ValueSource(strings = { "", "short" })
    void register_shouldRejectInvalidPasswordBeforeCreatingData(String password) throws Exception {
        users.role();
        RegisterRequest request = registration();
        request.setPassword(password);

        mvc.perform(
            withCsrf(post("/api/auth/register")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        ).andExpect(status().isBadRequest());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class)).isZero();
    }

    @Test
    void login_shouldAuthenticatePersistedCredentialsDespiteStaleCookie() throws Exception {
        LoginRequest request = credentials();

        mvc.perform(
            withCsrf(post("/api/auth/login")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .cookie(new Cookie("access_token", "expired-token"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isNoContent())
            .andExpect(cookie().httpOnly("access_token", true))
            .andExpect(cookie().maxAge("access_token", 900));
    }

    @Test
    void login_shouldReturnUnauthorizedWithoutCookie_whenCredentialsAreWrong() throws Exception {
        LoginRequest request = credentials();
        request.setPassword("WrongPassword123!");

        mvc.perform(
            withCsrf(post("/api/auth/login")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isUnauthorized())
            .andExpect(cookie().doesNotExist("access_token"));
    }

    @Test
    void login_shouldReturnForbidden_whenCsrfIsMissing() throws Exception {
        mvc.perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(registration()))
        ).andExpect(status().isForbidden());
    }

    @Test
    void logout_shouldExpireCookieEvenWhenOldTokenIsInvalid() throws Exception {
        mvc.perform(
            withCsrf(post("/api/auth/logout")).header("Idempotency-Key", java.util.UUID.randomUUID().toString()).cookie(new Cookie("access_token", "invalid"))
        )
            .andExpect(status().isNoContent())
            .andExpect(cookie().maxAge("access_token", 0))
            .andExpect(cookie().httpOnly("access_token", true));
    }

    @Test
    void changePassword_shouldCommitNewPasswordForAuthenticatedIdentity() throws Exception {
        LoginRequest login = credentials();
        Long user = jdbc.queryForObject(
            "SELECT id FROM users WHERE username=?",
            Long.class,
            login.getUsername()
        );
        ChangePasswordRequest request = new ChangePasswordRequest();
        request.setCurrentPassword(login.getPassword());
        request.setNewPassword("NewPassword123!");

        mvc.perform(
            withCsrf(put("/api/auth/password")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .cookie(accessToken(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        ).andExpect(status().isNoContent());

        assertThat(
            passwordEncoder.matches(
                request.getNewPassword(),
                jdbc.queryForObject("SELECT password FROM users WHERE id=?", String.class, user)
            )
        ).isTrue();
    }

    @Test
    void changePassword_shouldReturnBadRequestAndPreserveHash_whenCurrentPasswordIsWrong()
        throws Exception {
        LoginRequest login = credentials();
        Long user = jdbc.queryForObject(
            "SELECT id FROM users WHERE username=?",
            Long.class,
            login.getUsername()
        );
        String original = jdbc.queryForObject(
            "SELECT password FROM users WHERE id=?",
            String.class,
            user
        );
        ChangePasswordRequest request = new ChangePasswordRequest();
        request.setCurrentPassword("IncorrectPassword!");
        request.setNewPassword("NewPassword123!");

        mvc.perform(
            withCsrf(put("/api/auth/password")).header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                .cookie(accessToken(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        ).andExpect(status().isBadRequest());

        assertThat(
            jdbc.queryForObject("SELECT password FROM users WHERE id=?", String.class, user)
        ).isEqualTo(original);
    }

    private RegisterRequest registration() {
        RegisterRequest request = new RegisterRequest();
        request.setUsername("api-registration");
        request.setPassword("Password123!");
        return request;
    }

    private LoginRequest credentials() {
        Long id = new AuthFixtures(entityManager, transactionManager).passwordUser(
            passwordEncoder.encode("Password123!")
        );
        LoginRequest request = new LoginRequest();
        request.setUsername(
            jdbc.queryForObject("SELECT username FROM users WHERE id=?", String.class, id)
        );
        request.setPassword("Password123!");
        return request;
    }
}
