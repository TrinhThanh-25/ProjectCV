package com.example.demo.auth.service;

import com.example.demo.auth.dto.request.ChangePasswordRequest;
import com.example.demo.auth.dto.request.LoginRequest;
import com.example.demo.auth.dto.response.SessionResponse;
import com.example.demo.auth.dto.response.TokenResponse;
import com.example.demo.common.response.PageResponse;
import java.util.UUID;
import org.springframework.data.domain.Pageable;

public interface AuthService {
    TokenResponse register(LoginRequest registerRequest);

    TokenResponse login(LoginRequest loginRequest);

    void logout(String refreshToken);

    void logoutOtherSessions(Long userId, String refreshToken);

    void logoutSession(Long userId, UUID sessionId);

    PageResponse<SessionResponse> getSessions(Long userId, String refreshToken, Pageable pageable);

    TokenResponse refresh(String refreshToken);

    void changePassword(Long userId, ChangePasswordRequest changePasswordRequest);
}
