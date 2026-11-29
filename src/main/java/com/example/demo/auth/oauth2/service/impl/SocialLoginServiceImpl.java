package com.example.demo.auth.oauth2.service.impl;

import com.example.demo.auth.oauth2.entity.SocialAccount;
import com.example.demo.auth.oauth2.enums.SocialProvider;
import com.example.demo.auth.oauth2.service.SocialAccountService;
import com.example.demo.auth.oauth2.service.SocialLoginService;
import com.example.demo.auth.oauth2.user.OAuth2UserInfo;
import com.example.demo.cart.service.CartService;
import com.example.demo.user.entity.User;
import com.example.demo.user.service.UserService;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SocialLoginServiceImpl implements SocialLoginService {

    private final SocialAccountService socialAccountService;
    private final UserService userService;
    private final CartService cartService;

    public SocialLoginServiceImpl(
        SocialAccountService socialAccountService,
        UserService userService,
        CartService cartService
    ) {
        this.socialAccountService = socialAccountService;
        this.userService = userService;
        this.cartService = cartService;
    }

    @Override
    @Transactional
    public User getSocialLoginUserEntity(SocialProvider provider, OAuth2UserInfo userInfo) {
        Objects.requireNonNull(provider, "provider");
        Objects.requireNonNull(userInfo, "userInfo");
        String providerUserId = userInfo.getProviderUserId();
        socialAccountService.validateProviderUserId(providerUserId);
        String email = userInfo.getEmail();
        if (email != null && email.isBlank()) {
            email = null;
        }

        Optional<SocialAccount> existingAccount = socialAccountService.getSocialAccountEntity(
            provider,
            providerUserId
        );

        if (existingAccount.isPresent()) {
            SocialAccount account = existingAccount.get();
            User linkedUser = socialAccountService.getLinkedUserEntity(account);
            account.setProviderEmail(email);
            account.setLastLoginAt(Instant.now());
            socialAccountService.saveSocialAccount(account);
            return linkedUser;
        }

        User user = userService.getRegisteredSocialUserEntity(
            email,
            userInfo.getName()
        );
        cartService.createCartForUser(user);

        Instant now = Instant.now();
        SocialAccount account = SocialAccount.builder()
            .provider(provider)
            .providerUserId(providerUserId)
            .providerEmail(email)
            .linkedAt(now)
            .lastLoginAt(now)
            .user(user)
            .build();
        socialAccountService.saveSocialAccount(account);
        return user;
    }
}
