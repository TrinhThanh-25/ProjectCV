package com.example.demo.auth.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.auth.oauth2.entity.SocialAccount;
import com.example.demo.auth.oauth2.enums.SocialProvider;
import com.example.demo.auth.oauth2.repository.SocialAccountRepository;
import com.example.demo.config.RepositoryIntegrationSupport;
import com.example.demo.fixture.auth.AuthFixtures;
import com.example.demo.fixture.user.UserFixtures;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class SocialAccountRepositoryIT extends RepositoryIntegrationSupport {

    @Autowired
    SocialAccountRepository repository;

    @Test
    void findByProviderAndProviderUserId_shouldFetchUserRolesAndPermissions() {
        Long userId = new UserFixtures(entityManager, transactionManager).user();
        new AuthFixtures(entityManager, transactionManager).googleAccount(userId, "provider-1");
        flushAndClear();

        SocialAccount account = repository
            .findByProviderAndProviderUserId(SocialProvider.GOOGLE, "provider-1")
            .orElseThrow();

        assertThat(account.getUser().getId()).isEqualTo(userId);
        assertThat(Hibernate.isInitialized(account.getUser())).isTrue();
        assertThat(Hibernate.isInitialized(account.getUser().getRoles())).isTrue();
        assertThat(account.getUser().getRoles()).allSatisfy(role ->
            assertThat(Hibernate.isInitialized(role.getPermissions())).isTrue()
        );
    }

    @Test
    void findByProviderAndProviderUserId_shouldReturnEmpty_whenIdentifierDoesNotMatch() {
        Long userId = new UserFixtures(entityManager, transactionManager).user();
        new AuthFixtures(entityManager, transactionManager).googleAccount(userId, "provider-1");
        flushAndClear();

        assertThat(
            repository.findByProviderAndProviderUserId(SocialProvider.GOOGLE, "other")
        ).isEmpty();
    }
}
