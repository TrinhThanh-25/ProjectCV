package com.example.demo.auth.controller;

import static com.example.demo.testdata.auth.AuthTestData.changePasswordRequest;
import static com.example.demo.testdata.auth.AuthTestData.loginRequest;
import static com.example.demo.testdata.auth.AuthTestData.registerRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.argThat;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.auth.dto.request.ChangePasswordRequest;
import com.example.demo.auth.dto.request.LoginRequest;
import com.example.demo.auth.dto.request.RegisterRequest;
import com.example.demo.auth.security.JwtCookieService;
import com.example.demo.auth.service.AuthService;
import com.example.demo.config.ControllerTestSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@WebMvcTest(AuthenticationController.class)
class AuthenticationControllerTest extends ControllerTestSupport {

    @MockitoBean
    AuthService authService;

    @MockitoBean
    JwtCookieService jwtCookieService;

    @Test
    void register_shouldReturnCreatedAndWriteAccessTokenCookie() throws Exception {
        RegisterRequest request = registerRequest();
        when(authService.register(any())).thenReturn("token");
        TestSecurityContextHolder.clearContext();

        mvc.perform(
            post("/api/auth/register")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isCreated())
            .andExpect(content().string(""));

        ArgumentCaptor<LoginRequest> captor = ArgumentCaptor.forClass(LoginRequest.class);

        verify(authService).register(captor.capture());

        assertThat(captor.getValue().getUsername()).isEqualTo(request.getUsername());
        assertThat(captor.getValue().getPassword()).isEqualTo(request.getPassword());

        verify(jwtCookieService).writeAccessToken(any(), eq("token"));
    }

    @Test
    void register_shouldRejectShortPasswordBeforeCallingService() throws Exception {
        RegisterRequest request = registerRequest();
        request.setPassword("short");
        mvc.perform(
            post("/api/auth/register")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        ).andExpect(status().isBadRequest());

        verifyNoInteractions(authService, jwtCookieService);
    }

    @Test
    void login_shouldReturnNoContentAndWriteAccessTokenCookie() throws Exception {
        LoginRequest request = loginRequest();
        when(authService.login(any())).thenReturn("token");
        TestSecurityContextHolder.clearContext();

        mvc.perform(
            post("/api/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isNoContent())
            .andExpect(content().string(""));

        verify(authService).login(
            argThat(
                bound ->
                    bound.getUsername().equals("alice") &&
                    bound.getPassword().equals("Password123!")
            )
        );
        verify(jwtCookieService).writeAccessToken(any(), eq("token"));
    }

    @ParameterizedTest(name = "username={0} → bad request")
    @NullAndEmptySource
    @ValueSource(strings = " ")
    void login_shouldRejectInvalidUsernameBeforeCallingService(String username) throws Exception {
        LoginRequest request = loginRequest();
        request.setUsername(username);
        mvc.perform(
            post("/api/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        ).andExpect(status().isBadRequest());

        verifyNoInteractions(authService, jwtCookieService);
    }

    @Test
    void login_shouldRejectMissingCsrfBeforeCallingService() throws Exception {
        mvc.perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(loginRequest()))
        )
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.message").value("Access denied"));

        verifyNoInteractions(authService, jwtCookieService);
    }

    @Test
    void logout_shouldClearAuthenticationAndCookie() throws Exception {
        mvc.perform(post("/api/auth/logout").with(csrf())).andExpect(status().isNoContent());

        verify(authService).logout();
        verify(jwtCookieService).clearAccessToken(any());
    }

    @Test
    void changePassword_shouldBindPasswordsAndUseAuthenticatedUserId() throws Exception {
        ChangePasswordRequest request = changePasswordRequest();
        mvc.perform(
            put("/api/auth/password")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        ).andExpect(status().isNoContent());

        verify(authService).changePassword(
            eq(1L),
            argThat(
                bound ->
                    bound.getCurrentPassword().equals("Password123!") &&
                    bound.getNewPassword().equals("NewPassword123!")
            )
        );
    }

    @Test
    void changePassword_shouldRejectAnonymousRequest() throws Exception {
        TestSecurityContextHolder.clearContext();
        mvc.perform(
            put("/api/auth/password")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(changePasswordRequest()))
        ).andExpect(status().isUnauthorized());

        verifyNoInteractions(authService);
    }
}
