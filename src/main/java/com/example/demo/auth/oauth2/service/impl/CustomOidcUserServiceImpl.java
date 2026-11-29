package com.example.demo.auth.oauth2.service.impl;

import com.example.demo.auth.oauth2.enums.SocialProvider;
import com.example.demo.auth.oauth2.service.CustomOidcUserService;
import com.example.demo.auth.oauth2.service.SocialLoginService;
import com.example.demo.auth.oauth2.service.SocialAuthenticationService;
import com.example.demo.auth.oauth2.user.CustomOidcUser;
import com.example.demo.auth.oauth2.user.OAuth2UserInfo;
import com.example.demo.auth.oauth2.user.OAuth2UserInfoFactory;
import com.example.demo.user.entity.User;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

@Service
public class CustomOidcUserServiceImpl extends OidcUserService implements CustomOidcUserService {

    private final OAuth2UserInfoFactory userInfoFactory;
    private final SocialLoginService socialLoginService;
    private final SocialAuthenticationService socialAuthenticationService;

    public CustomOidcUserServiceImpl(
        OAuth2UserInfoFactory userInfoFactory,
        SocialLoginService socialLoginService,
        SocialAuthenticationService socialAuthenticationService
    ) {
        this.userInfoFactory = userInfoFactory;
        this.socialLoginService = socialLoginService;
        this.socialAuthenticationService = socialAuthenticationService;
    }

    @Override
    public OidcUser loadUser(OidcUserRequest userRequest) throws OAuth2AuthenticationException {
        socialAuthenticationService.validateProvider(
            userRequest.getClientRegistration().getRegistrationId(),
            "google"
        );

        OidcUser providerUser = super.loadUser(userRequest);
        try {
            OAuth2UserInfo userInfo = userInfoFactory.create(
                SocialProvider.GOOGLE,
                providerUser.getAttributes()
            );
            User user = socialLoginService.getSocialLoginUserEntity(
                SocialProvider.GOOGLE,
                userInfo
            );
            return new CustomOidcUser(providerUser, user);
        } catch (RuntimeException exception) {
            throw socialAuthenticationService.socialLoginFailed(exception);
        }
    }
}
