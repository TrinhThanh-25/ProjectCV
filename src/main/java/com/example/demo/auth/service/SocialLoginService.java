package com.example.demo.auth.service;

import com.example.demo.auth.enums.SocialProvider;
import com.example.demo.auth.oauth2.user.OAuth2UserInfo;
import com.example.demo.user.entity.User;

public interface SocialLoginService {
    User getSocialLoginUserEntity(SocialProvider provider, OAuth2UserInfo userInfo);
}
