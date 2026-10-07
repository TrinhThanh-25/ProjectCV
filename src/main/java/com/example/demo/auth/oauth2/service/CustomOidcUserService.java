package com.example.demo.auth.oauth2.service;

import com.example.demo.auth.enums.SocialProvider;
import com.example.demo.auth.oauth2.user.CustomOidcUser;
import com.example.demo.auth.oauth2.user.OAuth2UserInfo;
import com.example.demo.auth.oauth2.user.OAuth2UserInfoFactory;
import com.example.demo.auth.service.SocialLoginService;
import com.example.demo.user.entity.User;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

@Service
public class CustomOidcUserService extends OidcUserService {
    private final OAuth2UserInfoFactory userInfoFactory;
    private final SocialLoginService socialLoginService;

    public CustomOidcUserService(
            OAuth2UserInfoFactory userInfoFactory,
            SocialLoginService socialLoginService
    ) {
        this.userInfoFactory = userInfoFactory;
        this.socialLoginService = socialLoginService;
    }

    @Override
    public OidcUser loadUser(OidcUserRequest userRequest) throws OAuth2AuthenticationException {
        if (!"google".equals(userRequest.getClientRegistration().getRegistrationId())) {
            throw new OAuth2AuthenticationException(new OAuth2Error("unsupported_social_provider"));
        }

        OidcUser providerUser = super.loadUser(userRequest);
        try {
            OAuth2UserInfo userInfo = userInfoFactory.create(
                    SocialProvider.GOOGLE, providerUser.getAttributes());
            User user = socialLoginService.processSocialLogin(SocialProvider.GOOGLE, userInfo);
            return new CustomOidcUser(providerUser, user);
        } catch (RuntimeException exception) {
            throw new OAuth2AuthenticationException(
                    new OAuth2Error("social_login_failed"), exception);
        }
    }
}
