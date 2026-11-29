package com.example.demo.auth.oauth2.service;

import com.example.demo.auth.oauth2.entity.SocialAccount;
import com.example.demo.auth.oauth2.enums.SocialProvider;
import com.example.demo.user.entity.User;
import java.util.Optional;

public interface SocialAccountService {
    Optional<SocialAccount> getSocialAccountEntity(SocialProvider provider, String providerUserId);

    void saveSocialAccount(SocialAccount socialAccount);

    void validateProviderUserId(String providerUserId);

    User getLinkedUserEntity(SocialAccount account);
}
