package com.example.demo;

import com.example.demo.auth.oauth2.OAuth2LoginFailureHandler;
import com.example.demo.auth.oauth2.OAuth2LoginSuccessHandler;
import com.example.demo.auth.oauth2.user.CustomOAuth2User;
import com.example.demo.auth.oauth2.user.CustomOidcUser;
import com.example.demo.auth.service.JwtService;
import com.example.demo.auth.security.JwtCookieService;
import com.example.demo.user.entity.Role;
import com.example.demo.user.entity.User;
import com.example.demo.user.enums.AccountStatus;
import com.example.demo.user.enums.RoleName;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class OAuth2LoginHandlerTests {
    private static final String FRONTEND_URL = "http://localhost:5500/Frontend/pages/auth/login.html";
    private static final String FAILURE_URL = FRONTEND_URL + "?error=oauth2_login_failed";
    private final JwtService jwtService = mock(JwtService.class);
    private final JwtCookieService cookieService = new JwtCookieService(jwtService, false, "Lax");
    private final OAuth2LoginFailureHandler failureHandler = new OAuth2LoginFailureHandler(FRONTEND_URL);
    private final OAuth2LoginSuccessHandler successHandler =
            new OAuth2LoginSuccessHandler(jwtService, cookieService, failureHandler, FRONTEND_URL);

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest
    @ValueSource(strings = {"google", "facebook"})
    void successUsesLocalUsernameAndRolesInsteadOfProviderScopes(String registrationId) throws Exception {
        User user = new User();
        user.setUsername("local-user");
        user.setAccountStatus(AccountStatus.ACTIVE);
        Role role = new Role();
        role.setRoleName(RoleName.USER);
        user.setRoles(List.of(role));
        when(jwtService.generateAccessToken(any())).thenReturn("app-jwt");
        when(jwtService.getAccessTokenExpirationSeconds()).thenReturn(3600L);
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpSession session = (MockHttpSession) request.getSession();
        MockHttpServletResponse response = new MockHttpServletResponse();
        Authentication authentication = token(registrationId, user);
        SecurityContextHolder.getContext().setAuthentication(authentication);

        successHandler.onAuthenticationSuccess(request, response, authentication);

        assertEquals(302, response.getStatus());
        assertEquals(FRONTEND_URL + "?login=success", response.getRedirectedUrl());
        assertEquals("", response.getContentAsString());
        assertTrue(response.getHeader("Set-Cookie").contains("access_token=app-jwt"));
        assertTrue(response.getHeader("Set-Cookie").contains("HttpOnly"));
        assertTrue(response.getHeader("Set-Cookie").contains("SameSite=Lax"));
        ArgumentCaptor<Authentication> captor = ArgumentCaptor.forClass(Authentication.class);
        verify(jwtService).generateAccessToken(captor.capture());
        assertEquals("local-user", captor.getValue().getName());
        assertEquals(List.of("ROLE_USER"), captor.getValue().getAuthorities().stream()
                .map(authority -> authority.getAuthority()).toList());
        assertTrue(session.isInvalid());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertEquals("no-store", response.getHeader("Cache-Control"));
    }

    @Test
    void principalWithoutLocalUserCannotReceiveToken() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        successHandler.onAuthenticationSuccess(new MockHttpServletRequest(), response, token("google"));
        assertEquals(302, response.getStatus());
        assertEquals(FAILURE_URL, response.getRedirectedUrl());
        assertNull(response.getHeader("Set-Cookie"));
        verifyNoInteractions(jwtService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"SUSPENDED", "BANNED", "INACTIVE"})
    void inactiveAccountCannotReceiveToken(String status) throws Exception {
        User user = new User();
        user.setAccountStatus(AccountStatus.valueOf(status));
        MockHttpServletResponse response = new MockHttpServletResponse();
        successHandler.onAuthenticationSuccess(new MockHttpServletRequest(), response, token("facebook", user));
        assertEquals(302, response.getStatus());
        assertEquals(FAILURE_URL, response.getRedirectedUrl());
        assertNull(response.getHeader("Set-Cookie"));
        verifyNoInteractions(jwtService);
    }

    @Test
    void failureCleansSessionAndDoesNotExposeExceptionDetails() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpSession session = (MockHttpSession) request.getSession();
        SecurityContextHolder.getContext().setAuthentication(token("google"));
        MockHttpServletResponse response = new MockHttpServletResponse();
        failureHandler.onAuthenticationFailure(request, response,
                new BadCredentialsException("private-provider-details"));
        assertEquals(302, response.getStatus());
        assertFalse(response.getContentAsString().contains("private-provider-details"));
        assertEquals(FAILURE_URL, response.getHeader("Location"));
        assertFalse(response.getHeader("Location").contains("private-provider-details"));
        assertTrue(session.isInvalid());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void redirectPreservesExistingQueryAndFragmentAndReplacesError() throws Exception {
        OAuth2LoginFailureHandler handler = new OAuth2LoginFailureHandler(
                FRONTEND_URL + "?next=profile&error=old#login");
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationFailure(request, response, new BadCredentialsException("failed"));

        assertEquals(FRONTEND_URL + "?next=profile&error=oauth2_login_failed#login",
                response.getRedirectedUrl());
        assertNull(request.getSession(false));
    }

    @Test
    void principalForDifferentProviderCannotReceiveToken() throws Exception {
        OAuth2User principal = token("facebook", new User()).getPrincipal();
        Authentication authentication = new OAuth2AuthenticationToken(
                principal, principal.getAuthorities(), "google");
        MockHttpServletResponse response = new MockHttpServletResponse();

        successHandler.onAuthenticationSuccess(new MockHttpServletRequest(), response, authentication);

        assertEquals(FAILURE_URL, response.getRedirectedUrl());
        assertNull(response.getHeader("Set-Cookie"));
        verifyNoInteractions(jwtService);
    }

    @Test
    void unsupportedProviderCannotReceiveToken() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        successHandler.onAuthenticationSuccess(new MockHttpServletRequest(), response, token("unknown"));

        assertEquals(FAILURE_URL, response.getRedirectedUrl());
        assertNull(response.getHeader("Set-Cookie"));
        verifyNoInteractions(jwtService);
    }

    private OAuth2AuthenticationToken token(String registrationId) {
        String idAttribute = registrationId.equals("google") ? "sub" : "id";
        DefaultOAuth2User principal = new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("SCOPE_email")),
                Map.of(idAttribute, "provider-id"), idAttribute);
        return new OAuth2AuthenticationToken(principal, principal.getAuthorities(), registrationId);
    }

    private OAuth2AuthenticationToken token(String registrationId, User user) {
        OAuth2User principal;
        if ("google".equals(registrationId)) {
            OidcUser providerUser = mock(OidcUser.class);
            when(providerUser.getAuthorities()).thenReturn(List.of(new SimpleGrantedAuthority("SCOPE_email")));
            principal = new CustomOidcUser(providerUser, user);
        } else {
            DefaultOAuth2User providerUser = new DefaultOAuth2User(
                    List.of(new SimpleGrantedAuthority("SCOPE_email")),
                    Map.of("id", "provider-id"), "id");
            principal = new CustomOAuth2User(providerUser, user);
        }
        return new OAuth2AuthenticationToken(principal, principal.getAuthorities(), registrationId);
    }
}
