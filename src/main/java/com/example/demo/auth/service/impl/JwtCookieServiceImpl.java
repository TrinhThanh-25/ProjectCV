package com.example.demo.auth.service.impl;

import com.example.demo.auth.dto.response.TokenResponse;
import com.example.demo.auth.exception.InvalidRefreshTokenException;
import com.example.demo.auth.service.JwtCookieService;
import com.example.demo.auth.service.JwtTokenService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

@Service
public class JwtCookieServiceImpl implements JwtCookieService {

    private static final String COOKIE_NAME = "access_token";
    private static final String REFRESH_COOKIE_NAME = "refresh_token";
    private static final String REFRESH_COOKIE_PATH = "/api/auth";

    private final JwtTokenService jwtService;
    private final boolean secure;
    private final String sameSite;

    public JwtCookieServiceImpl(
        JwtTokenService jwtService,
        @Value("${security.jwt.cookie.secure:true}") boolean secure,
        @Value("${security.jwt.cookie.same-site:Lax}") String sameSite
    ) {
        this.jwtService = jwtService;
        this.secure = secure;
        this.sameSite = sameSite;
    }

    @Override
    public void writeAccessToken(HttpServletResponse response, String accessToken) {
        response.addHeader(
            HttpHeaders.SET_COOKIE,
            cookie(accessToken, jwtService.getAccessTokenExpirationSeconds())
        );
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setHeader(HttpHeaders.PRAGMA, "no-cache");
    }

    @Override
    public void clearAccessToken(HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, cookie("", 0));
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setHeader(HttpHeaders.PRAGMA, "no-cache");
    }

    @Override
    public void writeTokens(HttpServletResponse response, TokenResponse tokens) {
        writeAccessToken(response, tokens.getAccessToken());
        long maxAge = Math.max(0, Duration.between(Instant.now(), tokens.getRefreshTokenExpiresAt()).getSeconds());
        response.addHeader(HttpHeaders.SET_COOKIE,
            refreshCookie(tokens.getRefreshToken(), maxAge));
    }

    @Override
    public void clearTokens(HttpServletResponse response) {
        clearAccessToken(response);
        response.addHeader(HttpHeaders.SET_COOKIE, refreshCookie("", 0));
    }

    @Override
    public String getRefreshToken(HttpServletRequest request) {
        String value = null;
        boolean found = false;
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (REFRESH_COOKIE_NAME.equals(cookie.getName())) {
                if (found) {
                    throw new InvalidRefreshTokenException();
                }
                found = true;
                value = cookie.getValue();
            }
        }
        return value;
    }

    private String refreshCookie(String value, long maxAgeSeconds) {
        return ResponseCookie.from(REFRESH_COOKIE_NAME, value)
            .httpOnly(true).secure(secure).sameSite(sameSite).path(REFRESH_COOKIE_PATH)
            .maxAge(maxAgeSeconds).build().toString();
    }

    private String cookie(String value, long maxAgeSeconds) {
        return ResponseCookie.from(COOKIE_NAME, value)
            .httpOnly(true)
            .secure(secure)
            .sameSite(sameSite)
            .path("/")
            .maxAge(maxAgeSeconds)
            .build()
            .toString();
    }
}
