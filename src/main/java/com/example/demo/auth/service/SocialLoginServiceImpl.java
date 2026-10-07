package com.example.demo.auth.service;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.demo.auth.entity.SocialAccount;
import com.example.demo.auth.enums.SocialProvider;
import com.example.demo.auth.oauth2.user.OAuth2UserInfo;
import com.example.demo.cart.service.CartService;
import com.example.demo.user.entity.User;
import com.example.demo.user.service.UserAccountService;

@Service
public class SocialLoginServiceImpl implements SocialLoginService {
    private final SocialAccountService socialAccountService;
    private final UserAccountService userAccountService;
    private final CartService cartService;

    public SocialLoginServiceImpl(
            SocialAccountService socialAccountService,
            UserAccountService userAccountService,
            CartService cartService
    ) {
        this.socialAccountService = socialAccountService;
        this.userAccountService = userAccountService;
        this.cartService = cartService;
    }

    @Override
    @Transactional
    public User processSocialLogin(
            SocialProvider provider,
            OAuth2UserInfo userInfo
    ) {
        Objects.requireNonNull(provider, "provider");
        Objects.requireNonNull(userInfo, "userInfo");
        String providerUserId = userInfo.getProviderUserId();
        if (providerUserId == null || providerUserId.isBlank()) {
            throw new IllegalArgumentException("Missing social account identifier");
        }
        String email = userInfo.getEmail();
        if (email != null && email.isBlank()) {
            email = null;
        }

        Optional<SocialAccount> existingAccount = socialAccountService.findSocialAccount(provider, providerUserId);
        Optional<User> existingUser = userAccountService.findUserByEmail(email);

        if (existingAccount.isPresent()) {
            SocialAccount account = existingAccount.get();
            User linkedUser = account.getUser();
            if (linkedUser == null) {
                throw new IllegalStateException("Social account has no linked user");
            }
            if (existingUser.isPresent() && !Objects.equals(existingUser.get().getId(), linkedUser.getId())) {
                throw new IllegalStateException("Social account is linked to a different user");
            }
            account.setProviderEmail(email);
            account.setLastLoginAt(LocalDateTime.now());
            socialAccountService.saveSocialAccount(account);
            return linkedUser;
        }

        String providerEmail = email;
        User user = existingUser.orElseGet(() -> {
            User created = userAccountService.registerSocialUser(
                    providerEmail, userInfo.getName(), userInfo.getImageUrl());
            cartService.createCartForUser(created);
            return created;
        });

        LocalDateTime now = LocalDateTime.now();
        SocialAccount account = new SocialAccount();
        account.setProvider(provider);
        account.setProviderUserId(providerUserId);
        account.setProviderEmail(email);
        account.setLinkedAt(now);
        account.setLastLoginAt(now);
        account.setUser(user);
        socialAccountService.saveSocialAccount(account);
        return user;
    }
}
