package com.example.demo.auth.service.impl;

import com.example.demo.auth.dto.request.ChangePasswordRequest;
import com.example.demo.auth.dto.request.LoginRequest;
import com.example.demo.auth.dto.response.SessionResponse;
import com.example.demo.auth.dto.response.TokenResponse;
import com.example.demo.auth.service.AuthService;
import com.example.demo.auth.service.RefreshTokenService;
import com.example.demo.cart.service.CartService;
import com.example.demo.common.response.PageResponse;
import com.example.demo.user.entity.User;
import com.example.demo.user.service.UserService;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthServiceImpl implements AuthService {

    private final AuthenticationManager authenticationManager;
    private final RefreshTokenService refreshTokenService;
    private final UserService userService;
    private final CartService cartService;

    public AuthServiceImpl(
        AuthenticationManager authenticationManager,
        RefreshTokenService refreshTokenService,
        UserService userService,
        CartService cartService
    ) {
        this.authenticationManager = authenticationManager;
        this.refreshTokenService = refreshTokenService;
        this.userService = userService;
        this.cartService = cartService;
    }

    @Override
    @Transactional
    public TokenResponse register(LoginRequest registerRequest) {
        User user = userService.getRegisteredUserEntity(
            registerRequest.getUsername(),
            registerRequest.getPassword()
        );
        cartService.createCartForUser(user);

        Authentication authentication = authenticate(registerRequest);
        return refreshTokenService.createTokens(authentication);
    }

    @Override
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public TokenResponse login(LoginRequest loginRequest) {
        Authentication authentication = authenticate(loginRequest);
        return refreshTokenService.createTokens(authentication);
    }

    @Override
    public void logout(String refreshToken) {
        refreshTokenService.revokeSession(refreshToken);
        SecurityContextHolder.clearContext();
    }

    @Override
    public TokenResponse refresh(String refreshToken) {
        return refreshTokenService.refreshTokens(refreshToken);
    }

    @Override
    public void logoutOtherSessions(Long userId, String refreshToken) {
        refreshTokenService.revokeOtherSessions(userId, refreshToken);
    }

    @Override
    public void logoutSession(Long userId, UUID sessionId) {
        refreshTokenService.revokeSession(userId, sessionId);
    }

    @Override
    public PageResponse<SessionResponse> getSessions(Long userId, String refreshToken, Pageable pageable) {
        return refreshTokenService.getSessions(userId, refreshToken, pageable);
    }

    @Override
    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest changePasswordRequest) {
        userService.changePassword(
            userId,
            changePasswordRequest.getCurrentPassword(),
            changePasswordRequest.getNewPassword()
        );
    }

    private Authentication authenticate(LoginRequest loginRequest) {
        UsernamePasswordAuthenticationToken authenticationToken =
            UsernamePasswordAuthenticationToken.unauthenticated(
                loginRequest.getUsername(),
                loginRequest.getPassword()
            );
        return authenticationManager.authenticate(authenticationToken);
    }
}
