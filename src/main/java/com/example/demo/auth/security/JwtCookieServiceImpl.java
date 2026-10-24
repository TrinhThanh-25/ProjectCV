package com.example.demo.auth.security;

import com.example.demo.auth.service.JwtService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

@Service
public class JwtCookieServiceImpl implements JwtCookieService {

    private static final String COOKIE_NAME = "access_token";

    private final JwtService jwtService;
    private final boolean secure;
    private final String sameSite;

    public JwtCookieServiceImpl(
        JwtService jwtService,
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
