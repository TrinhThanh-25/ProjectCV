package com.example.demo.auth.service;

import com.example.demo.auth.dto.response.SessionResponse;
import com.example.demo.auth.dto.response.TokenResponse;
import com.example.demo.common.response.PageResponse;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

public interface RefreshTokenService {
    TokenResponse createTokens(Authentication authentication);

    TokenResponse refreshTokens(String refreshToken);

    void revokeSession(String refreshToken);

    void revokeOtherSessions(Long userId, String refreshToken);

    void revokeSession(Long userId, UUID sessionId);

    PageResponse<SessionResponse> getSessions(Long userId, String refreshToken, Pageable pageable);

    int deleteExpiredSessions();
}
