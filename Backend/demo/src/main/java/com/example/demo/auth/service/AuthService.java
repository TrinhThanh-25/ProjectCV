package com.example.demo.auth.service;

import com.example.demo.auth.dto.request.ChangePasswordRequest;
import com.example.demo.auth.dto.request.LoginRequest;

public interface AuthService {
    String register(LoginRequest registerRequest);

    String login(LoginRequest loginRequest);

    void logout();

    void changePassword(Long userId, ChangePasswordRequest changePasswordRequest);
}
