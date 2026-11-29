package com.example.demo.auth.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;

class CookieBearerTokenResolverTest {

    private final CookieBearerTokenResolver resolver = new CookieBearerTokenResolver();

    @Test
    void resolve_shouldReadAccessTokenCookieAndIgnoreAuthorizationHeader() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/me/cart");
        request.addHeader("Authorization", "Bearer header-token");
        request.setCookies(
            new Cookie("other", "ignored"),
            new Cookie("access_token", "cookie-token")
        );

        assertThat(resolver.resolve(request)).isEqualTo("cookie-token");
    }

    @Test
    void resolve_shouldReturnNull_whenCookiesAreAbsent() {
        assertThat(resolver.resolve(new MockHttpServletRequest("GET", "/api/me/cart"))).isNull();
    }

    @ParameterizedTest(name = "cookie value={0} → no token")
    @NullAndEmptySource
    @ValueSource(strings = " ")
    void resolve_shouldIgnoreEmptyAccessTokenCookie(String value) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/me/cart");
        request.setCookies(new Cookie("access_token", value));

        assertThat(resolver.resolve(request)).isNull();
    }

    @ParameterizedTest(name = "{0} {1} → public token endpoint")
    @CsvSource({
        "POST,/api/auth/login",
        "POST,/api/auth/register",
        "POST,/api/auth/logout",
        "POST,/api/auth/refresh",
        "GET,/api/csrf",
        "GET,/oauth2/authorization/google",
        "GET,/login/oauth2/code/google",
    })
    void resolve_shouldIgnoreCookieOnPublicAuthenticationEndpoints(String method, String path) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, "/app" + path);
        request.setContextPath("/app");
        request.setCookies(new Cookie("access_token", "expired-token"));

        assertThat(resolver.resolve(request)).isNull();
    }

    @Test
    void resolve_shouldRejectDuplicateAccessTokenCookies() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/me/cart");
        request.setCookies(
            new Cookie("access_token", "first"),
            new Cookie("access_token", "second")
        );
        OAuth2AuthenticationException exception = assertThrows(
            OAuth2AuthenticationException.class,
            () -> resolver.resolve(request)
        );

        assertThat(exception.getError().getErrorCode()).isEqualTo("invalid_request");
    }

    @ParameterizedTest(name = "{0} {1} still resolves the access-token cookie")
    @CsvSource({
        "POST,/login/oauth2/code/google",
        "GET,/login/oauth2/code/google/other",
        "GET,/oauth2/authorization/google/other",
        "GET,/api/me",
    })
    void resolve_shouldReadCookie_whenRequestIsOutsidePublicLoginRoutes(String method, String path) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setCookies(new Cookie("access_token", "cookie-token"));

        assertThat(resolver.resolve(request)).isEqualTo("cookie-token");
    }
}
