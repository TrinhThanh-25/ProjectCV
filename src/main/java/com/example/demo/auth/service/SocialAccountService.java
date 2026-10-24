package com.example.demo.auth.service;

import com.example.demo.auth.entity.SocialAccount;
import com.example.demo.auth.enums.SocialProvider;
import com.example.demo.user.entity.User;
import java.util.Optional;

public interface SocialAccountService {
    Optional<SocialAccount> getSocialAccountEntity(SocialProvider provider, String providerUserId);

    void saveSocialAccount(SocialAccount socialAccount);

    void validateProviderUserId(String providerUserId);

    User getLinkedUserEntity(SocialAccount account);
}
