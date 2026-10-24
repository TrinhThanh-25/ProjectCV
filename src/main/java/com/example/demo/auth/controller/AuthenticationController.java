package com.example.demo.auth.controller;

import com.example.demo.auth.dto.request.ChangePasswordRequest;
import com.example.demo.auth.dto.request.LoginRequest;
import com.example.demo.auth.dto.request.RegisterRequest;
import com.example.demo.auth.security.JwtCookieService;
import com.example.demo.auth.service.AuthService;
import com.example.demo.auth.util.JwtUtils;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthenticationController {

    private final AuthService authService;
    private final JwtCookieService jwtCookieService;

    public AuthenticationController(AuthService authService, JwtCookieService jwtCookieService) {
        this.authService = authService;
        this.jwtCookieService = jwtCookieService;
    }

    @PostMapping("/register")
    public ResponseEntity<Void> register(
        @Valid @RequestBody RegisterRequest registerRequest,
        HttpServletResponse servletResponse
    ) {
        String accessToken = authService.register(registerRequest);
        jwtCookieService.writeAccessToken(servletResponse, accessToken);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @PostMapping("/login")
    public ResponseEntity<Void> login(
        @Valid @RequestBody LoginRequest loginRequest,
        HttpServletResponse servletResponse
    ) {
        String accessToken = authService.login(loginRequest);
        jwtCookieService.writeAccessToken(servletResponse, accessToken);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletResponse servletResponse) {
        authService.logout();
        jwtCookieService.clearAccessToken(servletResponse);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/password")
    public ResponseEntity<Void> changePassword(
        @AuthenticationPrincipal Jwt jwt,
        @Valid @RequestBody ChangePasswordRequest changePasswordRequest
    ) {
        Long userId = JwtUtils.getUserId(jwt);
        authService.changePassword(userId, changePasswordRequest);
        return ResponseEntity.noContent().build();
    }
}
