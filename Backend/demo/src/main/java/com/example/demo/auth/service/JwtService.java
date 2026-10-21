package com.example.demo.auth.service;

import org.springframework.security.core.Authentication;

public interface JwtService {
    String generateAccessToken(Authentication authentication);

    long getAccessTokenExpirationSeconds();
}
