package com.example.demo.auth.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.auth.oauth2.entity.SocialAccount;
import com.example.demo.auth.oauth2.enums.SocialProvider;
import com.example.demo.auth.oauth2.service.SocialAccountService;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.auth.AuthFixtures;
import com.example.demo.fixture.user.UserFixtures;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class SocialAccountServiceIT extends ServiceIntegrationSupport {

    @Autowired
    SocialAccountService service;

    @Test
    void getSocialAccountEntity_shouldReturnPersistedLinkWithLocalAuthorities() {
        Long userId = new UserFixtures(entityManager, transactionManager).user();
        new AuthFixtures(entityManager, transactionManager).googleAccount(userId, "provider-1");
        SocialAccount account = service
            .getSocialAccountEntity(SocialProvider.GOOGLE, "provider-1")
            .orElseThrow();

        assertThat(account.getUser().getId()).isEqualTo(userId);
        assertThat(account.getUser().getRoles()).isNotEmpty();
    }

    @Test
    void saveSocialAccount_shouldCommitUpdatedProviderEmail() {
        Long userId = new UserFixtures(entityManager, transactionManager).user();
        Long accountId = new AuthFixtures(entityManager, transactionManager).googleAccount(
            userId,
            "provider-1"
        );
        SocialAccount account = service
            .getSocialAccountEntity(SocialProvider.GOOGLE, "provider-1")
            .orElseThrow();
        account.setProviderEmail("updated@example.test");
        service.saveSocialAccount(account);

        assertThat(
            jdbc.queryForObject(
                "SELECT provider_email FROM social_accounts WHERE id=?",
                String.class,
                accountId
            )
        ).isEqualTo("updated@example.test");
    }

    @Test
    void getLinkedUserEntity_shouldReturnUserFromPersistedProviderLink() {
        Long owner = new UserFixtures(entityManager, transactionManager).user();
        new AuthFixtures(entityManager, transactionManager).googleAccount(owner, "provider-1");
        SocialAccount account = service
            .getSocialAccountEntity(SocialProvider.GOOGLE, "provider-1")
            .orElseThrow();

        assertThat(service.getLinkedUserEntity(account).getId()).isEqualTo(owner);
    }
}
