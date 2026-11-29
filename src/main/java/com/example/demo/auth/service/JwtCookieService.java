package com.example.demo.auth.service;

import com.example.demo.auth.dto.response.TokenResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public interface JwtCookieService {
    void writeAccessToken(HttpServletResponse response, String accessToken);

    void clearAccessToken(HttpServletResponse response);

    void writeTokens(HttpServletResponse response, TokenResponse tokens);

    void clearTokens(HttpServletResponse response);

    String getRefreshToken(HttpServletRequest request);
}
