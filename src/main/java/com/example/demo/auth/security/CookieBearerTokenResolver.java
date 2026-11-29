package com.example.demo.auth.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.server.resource.BearerTokenErrors;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.stereotype.Component;

@Component
public class CookieBearerTokenResolver implements BearerTokenResolver {

    private static final String COOKIE_NAME = "access_token";

    @Override
    public String resolve(HttpServletRequest request) {
        if (shouldSkipToken(request)) {
            return null;
        }

        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }

        String token = null;
        boolean found = false;
        for (Cookie cookie : cookies) {
            if (!COOKIE_NAME.equals(cookie.getName())) {
                continue;
            }
            if (found) {
                throw new OAuth2AuthenticationException(
                    BearerTokenErrors.invalidRequest("Multiple access_token cookies found")
                );
            }
            found = true;
            token = cookie.getValue();
        }

        return token == null || token.isBlank() ? null : token;
    }

    private boolean shouldSkipToken(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        String method = request.getMethod();
        return (
            ("POST".equals(method) &&
                ("/api/auth/login".equals(path) ||
                    "/api/auth/register".equals(path) ||
                    "/api/auth/refresh".equals(path) ||
                    "/api/auth/logout".equals(path))) ||
            ("GET".equals(method) &&
                ("/api/csrf".equals(path) ||
                    "/oauth2/authorization/google".equals(path) ||
                    "/login/oauth2/code/google".equals(path)))
        );
    }
}
