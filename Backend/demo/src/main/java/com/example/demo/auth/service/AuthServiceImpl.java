package com.example.demo.auth.service;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import com.example.demo.auth.dto.request.ChangePasswordRequest;
import com.example.demo.auth.dto.request.LoginRequest;
import com.example.demo.cart.service.CartService;
import com.example.demo.user.entity.User;
import com.example.demo.user.service.UserAccountService;


@Service
public class AuthServiceImpl implements AuthService {
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserAccountService userAccountService;
    private final CartService cartService;

    public AuthServiceImpl(
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            UserAccountService userAccountService,
            CartService cartService) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.userAccountService = userAccountService;
        this.cartService = cartService;
    }

    @Override
    public String register(LoginRequest registerRequest) {
        User user = userAccountService.registerUser(
                registerRequest.getUsername(),
                registerRequest.getPassword()
        );
        cartService.createCartForUser(user);

        Authentication authentication = authenticate(registerRequest);
        return jwtService.generateAccessToken(authentication);
    }

    @Override
    public String login(LoginRequest loginRequest) {
        Authentication authentication = authenticate(loginRequest);
        return jwtService.generateAccessToken(authentication);
    }

    @Override
    public void logout() {
        SecurityContextHolder.clearContext();
    }

    @Override
    public void changePassword(Long userId, ChangePasswordRequest changePasswordRequest) {
        userAccountService.changePassword(userId, changePasswordRequest.getCurrentPassword(), changePasswordRequest.getNewPassword());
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
