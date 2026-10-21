package com.example.demo.auth.service;

import com.example.demo.auth.entity.SocialAccount;
import com.example.demo.auth.enums.SocialProvider;
import com.example.demo.auth.exception.InvalidSocialAccountStateException;
import com.example.demo.auth.repository.SocialAccountRepository;
import com.example.demo.user.entity.User;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SocialAccountServiceImpl implements SocialAccountService {

    private final SocialAccountRepository socialAccountRepository;

    public SocialAccountServiceImpl(SocialAccountRepository socialAccountRepository) {
        this.socialAccountRepository = socialAccountRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SocialAccount> getSocialAccountEntity(
        SocialProvider provider,
        String providerUserId
    ) {
        return socialAccountRepository.findByProviderAndProviderUserId(provider, providerUserId);
    }

    @Override
    @Transactional
    public void saveSocialAccount(SocialAccount socialAccount) {
        socialAccountRepository.save(socialAccount);
    }

    @Override
    public void validateProviderUserId(String providerUserId) {
        if (providerUserId == null || providerUserId.isBlank()) {
            throw new InvalidSocialAccountStateException("Missing social account identifier");
        }
    }

    @Override
    public User getLinkedUserEntity(SocialAccount account) {
        User linkedUser = account.getUser();
        if (linkedUser == null) {
            throw new InvalidSocialAccountStateException("Social account has no linked user");
        }
        return linkedUser;
    }
}
