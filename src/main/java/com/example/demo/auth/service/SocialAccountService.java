package com.example.demo.auth.service;

import java.util.Optional;

import org.springframework.stereotype.Service;

import com.example.demo.auth.entity.SocialAccount;
import com.example.demo.auth.enums.SocialProvider;
import com.example.demo.auth.repository.SocialAccountRepository;

@Service
public class SocialAccountService {
    private final SocialAccountRepository socialAccountRepository;

    public SocialAccountService(SocialAccountRepository socialAccountRepository) {
        this.socialAccountRepository = socialAccountRepository;
    }

    public Optional<SocialAccount> findSocialAccount(
            SocialProvider provider,
            String providerUserId) {
        return socialAccountRepository.findByProviderAndProviderUserId(provider, providerUserId);
    }

    public SocialAccount saveSocialAccount(SocialAccount socialAccount) {
        return socialAccountRepository.save(socialAccount);
    }
}
