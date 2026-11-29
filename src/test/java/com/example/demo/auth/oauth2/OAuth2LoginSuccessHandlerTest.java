package com.example.demo.auth.oauth2;

import static com.example.demo.testdata.auth.AuthTestData.oidcUser;
import static com.example.demo.testdata.auth.AuthTestData.tokens;
import static com.example.demo.testdata.user.UserTestData.activeUser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.demo.auth.oauth2.user.CustomOidcUser;
import com.example.demo.auth.service.JwtCookieService;
import com.example.demo.auth.service.RefreshTokenService;
import com.example.demo.auth.dto.response.TokenResponse;
import com.example.demo.user.entity.User;
import com.example.demo.user.enums.AccountStatus;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;

@ExtendWith(MockitoExtension.class)
class OAuth2LoginSuccessHandlerTest {

    @Mock
    RefreshTokenService refreshTokenService;

    @Mock
    JwtCookieService jwtCookieService;

    @Mock
    OAuth2LoginFailureHandler oauth2LoginFailureHandler;

    private OAuth2LoginSuccessHandler handler;

    @BeforeEach
    void setUp() {
        handler = new OAuth2LoginSuccessHandler(
            refreshTokenService,
            jwtCookieService,
            oauth2LoginFailureHandler,
            "https://frontend.test/?error=old"
        );
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void onAuthenticationSuccess_shouldIssueLocalTokenClearSessionAndRedirect() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        request.setSession(session);
        MockHttpServletResponse response = new MockHttpServletResponse();
        Authentication authentication = new OAuth2AuthenticationToken(
            new CustomOidcUser(oidcUser(), activeUser()),
            List.of(),
            "google"
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);
        TokenResponse tokens = tokens();
        when(refreshTokenService.createTokens(any())).thenReturn(tokens);

        handler.onAuthenticationSuccess(request, response, authentication);

        ArgumentCaptor<Authentication> captor = ArgumentCaptor.forClass(Authentication.class);

        verify(refreshTokenService).createTokens(captor.capture());

        assertThat(captor.getValue().getName()).isEqualTo("alice");
        assertThat(captor.getValue().getAuthorities())
            .extracting("authority")
            .contains("ROLE_USER", "PROFILE_MANAGE");

        verify(jwtCookieService).writeTokens(response, tokens);

        assertThat(response.getRedirectedUrl()).isEqualTo("https://frontend.test/?login=success");
        assertThat(session.isInvalid()).isTrue();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();

        verifyNoInteractions(oauth2LoginFailureHandler);
    }

    @ParameterizedTest(name = "status={0} → login refused")
    @EnumSource(value = AccountStatus.class, names = { "INACTIVE", "SUSPENDED", "BANNED" })
    void onAuthenticationSuccess_shouldDelegateFailure_whenAccountIsUnavailable(
        AccountStatus status
    ) throws Exception {
        User user = activeUser();
        user.setAccountStatus(status);
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        Authentication authentication = new OAuth2AuthenticationToken(
            new CustomOidcUser(oidcUser(), user),
            List.of(),
            "google"
        );

        handler.onAuthenticationSuccess(request, response, authentication);

        verify(oauth2LoginFailureHandler).onAuthenticationFailure(
            eq(request),
            eq(response),
            any(AuthenticationException.class)
        );
        verifyNoInteractions(refreshTokenService, jwtCookieService);
    }

    @Test
    void onAuthenticationSuccess_shouldRejectUnsupportedProvider() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        Authentication authentication = new OAuth2AuthenticationToken(
            new CustomOidcUser(oidcUser(), activeUser()),
            List.of(),
            "other"
        );

        handler.onAuthenticationSuccess(request, response, authentication);

        verify(oauth2LoginFailureHandler).onAuthenticationFailure(
            eq(request),
            eq(response),
            any(AuthenticationException.class)
        );
        verifyNoInteractions(refreshTokenService, jwtCookieService);
    }

    @Test
    void onAuthenticationSuccess_shouldRejectUnlinkedProviderPrincipal() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        Authentication authentication = new OAuth2AuthenticationToken(
            oidcUser(),
            List.of(),
            "google"
        );

        handler.onAuthenticationSuccess(request, response, authentication);

        verify(oauth2LoginFailureHandler).onAuthenticationFailure(
            eq(request),
            eq(response),
            any(AuthenticationException.class)
        );
        verifyNoInteractions(refreshTokenService, jwtCookieService);
    }

    @Test
    void onAuthenticationSuccess_shouldRejectNonOAuthAuthentication() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(
            request,
            response,
            UsernamePasswordAuthenticationToken.unauthenticated("alice", "password")
        );

        verify(oauth2LoginFailureHandler).onAuthenticationFailure(
            eq(request),
            eq(response),
            any(AuthenticationException.class)
        );
        verifyNoInteractions(refreshTokenService, jwtCookieService);
    }
}
