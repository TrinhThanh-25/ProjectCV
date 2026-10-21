package com.example.demo.auth.oauth2.service;

import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

public interface CustomOidcUserService extends OAuth2UserService<OidcUserRequest, OidcUser> {
    OidcUser loadUser(OidcUserRequest userRequest) throws OAuth2AuthenticationException;
}
