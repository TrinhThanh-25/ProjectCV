package com.example.demo.auth.oauth2.service.impl;

import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.stereotype.Service;

import com.example.demo.auth.oauth2.service.SocialAuthenticationService;

@Service
public class SocialAuthenticationServiceImpl implements SocialAuthenticationService {

    @Override
    public void validateProvider(String registrationId, String expectedProvider) {
        if (!expectedProvider.equals(registrationId)) {
            throw new OAuth2AuthenticationException(new OAuth2Error("unsupported_social_provider"));
        }
    }

    @Override
    public OAuth2AuthenticationException socialLoginFailed(RuntimeException cause) {
        return new OAuth2AuthenticationException(new OAuth2Error("social_login_failed"), cause);
    }
}
