package com.example.demo.auth.oauth2.user;

import java.util.Map;

public interface OAuth2UserInfo {

    String getProviderUserId();

    String getEmail();

    String getName();

    String getImageUrl();

    Map<String, Object> getAttributes();
}
