package com.example.demo.auth.oauth2.user;

public interface OAuth2UserInfo {
    String getProviderUserId();

    String getEmail();

    String getName();

}
