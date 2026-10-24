package com.example.demo.auth.service;

import com.example.demo.auth.dto.request.ChangePasswordRequest;
import com.example.demo.auth.dto.request.LoginRequest;
import com.example.demo.cart.service.CartService;
import com.example.demo.user.entity.User;
import com.example.demo.user.service.UserService;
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
    private final JwtService jwtService;
    private final UserService userService;
    private final CartService cartService;

    public AuthServiceImpl(
        AuthenticationManager authenticationManager,
        JwtService jwtService,
        UserService userService,
        CartService cartService
    ) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.userService = userService;
        this.cartService = cartService;
    }

    @Override
    @Transactional
    public String register(LoginRequest registerRequest) {
        User user = userService.getRegisteredUserEntity(
            registerRequest.getUsername(),
            registerRequest.getPassword()
        );
        cartService.createCartForUser(user);

        Authentication authentication = authenticate(registerRequest);
        return jwtService.generateAccessToken(authentication);
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public String login(LoginRequest loginRequest) {
        Authentication authentication = authenticate(loginRequest);
        return jwtService.generateAccessToken(authentication);
    }

    @Override
    public void logout() {
        SecurityContextHolder.clearContext();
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
