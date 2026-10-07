package com.example.demo.auth.oauth2.user;

import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.example.demo.auth.enums.SocialProvider;

@Component
public class OAuth2UserInfoFactory {

    public OAuth2UserInfo create(
            SocialProvider provider,
            Map<String, Object> attributes) {
        Objects.requireNonNull(provider, "provider");
        Objects.requireNonNull(attributes, "attributes");
        OAuth2UserInfo userInfo = switch (provider) {
            case GOOGLE -> new GoogleOAuth2UserInfo(attributes);
            case FACEBOOK -> new FacebookOAuth2UserInfo(attributes);
        };
        if (userInfo.getProviderUserId() == null) {
            throw new IllegalArgumentException("Missing social account identifier");
        }
        return userInfo;
    }
}
