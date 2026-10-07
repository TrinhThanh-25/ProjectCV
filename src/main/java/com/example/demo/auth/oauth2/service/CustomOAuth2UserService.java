package com.example.demo.auth.oauth2.service;

import com.example.demo.auth.enums.SocialProvider;
import com.example.demo.auth.oauth2.user.CustomOAuth2User;
import com.example.demo.auth.oauth2.user.OAuth2UserInfo;
import com.example.demo.auth.oauth2.user.OAuth2UserInfoFactory;
import com.example.demo.auth.service.SocialLoginService;
import com.example.demo.user.entity.User;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

@Service
public class CustomOAuth2UserService extends DefaultOAuth2UserService {
    private final OAuth2UserInfoFactory userInfoFactory;
    private final SocialLoginService socialLoginService;

    public CustomOAuth2UserService(
            OAuth2UserInfoFactory userInfoFactory,
            SocialLoginService socialLoginService
    ) {
        this.userInfoFactory = userInfoFactory;
        this.socialLoginService = socialLoginService;
    }

    @Override
    public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {
        if (!"facebook".equals(userRequest.getClientRegistration().getRegistrationId())) {
            throw new OAuth2AuthenticationException(new OAuth2Error("unsupported_social_provider"));
        }

        OAuth2User providerUser = super.loadUser(userRequest);
        try {
            OAuth2UserInfo userInfo = userInfoFactory.create(
                    SocialProvider.FACEBOOK, providerUser.getAttributes());
            User user = socialLoginService.processSocialLogin(SocialProvider.FACEBOOK, userInfo);
            return new CustomOAuth2User(providerUser, user);
        } catch (RuntimeException exception) {
            throw new OAuth2AuthenticationException(
                    new OAuth2Error("social_login_failed"), exception);
        }
    }
}
