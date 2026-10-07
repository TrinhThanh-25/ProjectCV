package com.example.demo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;

import com.example.demo.auth.security.CookieBearerTokenResolver;

import jakarta.servlet.http.Cookie;

class CookieBearerTokenResolverTests {
    private final CookieBearerTokenResolver resolver = new CookieBearerTokenResolver();

    @Test
    void readsAccessTokenCookieForProtectedRequest() {
        MockHttpServletRequest request = request("GET", "/api/users/me");
        request.setCookies(new Cookie("access_token", "cookie.jwt.token"));

        assertEquals("cookie.jwt.token", resolver.resolve(request));
    }

    @Test
    void stillAcceptsAuthorizationHeader() {
        MockHttpServletRequest request = request("GET", "/api/users/me");
        request.addHeader("Authorization", "Bearer header.jwt.token");

        assertEquals("header.jwt.token", resolver.resolve(request));
    }

    @Test
    void rejectsConflictingHeaderAndCookie() {
        MockHttpServletRequest request = request("GET", "/api/users/me");
        request.setCookies(new Cookie("access_token", "cookie.jwt.token"));
        request.addHeader("Authorization", "Bearer header.jwt.token");

        assertThrows(OAuth2AuthenticationException.class, () -> resolver.resolve(request));
    }

    @Test
    void expiredCookieDoesNotBlockPublicAuthenticationEndpoints() {
        for (String[] endpoint : new String[][] {
                {"POST", "/api/auth/login"},
                {"POST", "/api/auth/register"},
                {"GET", "/oauth2/authorization/google"},
                {"GET", "/login/oauth2/code/google"}
        }) {
            MockHttpServletRequest request = request(endpoint[0], endpoint[1]);
            request.setCookies(new Cookie("access_token", "expired.jwt.token"));
            assertNull(resolver.resolve(request));
        }
    }

    private MockHttpServletRequest request(String method, String path) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setServletPath(path);
        return request;
    }
}
