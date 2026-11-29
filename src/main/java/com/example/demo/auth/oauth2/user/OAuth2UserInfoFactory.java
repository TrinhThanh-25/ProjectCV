package com.example.demo.auth.oauth2.user;

import com.example.demo.auth.oauth2.enums.SocialProvider;
import com.example.demo.auth.oauth2.service.SocialAccountService;

import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OAuth2UserInfoFactory {

    private final SocialAccountService socialAccountService;

    public OAuth2UserInfo create(SocialProvider provider, Map<String, Object> attributes) {
        Objects.requireNonNull(provider, "provider");
        Objects.requireNonNull(attributes, "attributes");
        if (provider != SocialProvider.GOOGLE) {
            throw new OAuth2AuthenticationException(new OAuth2Error("unsupported_social_provider"));
        }
        OAuth2UserInfo userInfo = new GoogleOAuth2UserInfo(attributes);
        socialAccountService.validateProviderUserId(userInfo.getProviderUserId());
        return userInfo;
    }
}
