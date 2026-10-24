package com.example.demo.auth.service;

import org.springframework.security.oauth2.core.OAuth2AuthenticationException;

public interface SocialAuthenticationService {
    void validateProvider(String registrationId, String expectedProvider);

    OAuth2AuthenticationException socialLoginFailed(RuntimeException cause);
}
