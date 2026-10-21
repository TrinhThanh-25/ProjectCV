package com.example.demo.auth.security;

import jakarta.servlet.http.HttpServletResponse;

public interface JwtCookieService {
    void writeAccessToken(HttpServletResponse response, String accessToken);

    void clearAccessToken(HttpServletResponse response);
}
