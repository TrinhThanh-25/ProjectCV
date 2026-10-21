package com.example.demo.fixture.auth;

import static com.example.demo.testdata.common.UniqueTestData.unique;

import com.example.demo.auth.entity.SocialAccount;
import com.example.demo.auth.enums.SocialProvider;
import com.example.demo.fixture.common.JpaFixtureSupport;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.user.entity.User;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import org.springframework.transaction.PlatformTransactionManager;

public final class AuthFixtures extends JpaFixtureSupport {

    public AuthFixtures(
        EntityManager entityManager,
        PlatformTransactionManager transactionManager
    ) {
        super(entityManager, transactionManager);
    }

    public Long passwordUser(String encodedPassword) {
        Long userId = new UserFixtures(entityManager, transactionManager).user();
        return persistFixture(() -> {
            entityManager.find(User.class, userId).setPassword(encodedPassword);
            return userId;
        });
    }

    public Long googleAccount(Long userId, String providerUserId) {
        return persistFixture(() -> {
            SocialAccount account = SocialAccount.builder()
                .provider(SocialProvider.GOOGLE)
                .providerUserId(providerUserId)
                .providerEmail(unique("google_") + "@example.test")
                .user(entityManager.getReference(User.class, userId))
                .linkedAt(LocalDateTime.now().minusDays(1))
                .lastLoginAt(LocalDateTime.now().minusDays(1))
                .build();
            entityManager.persist(account);
            return account.getId();
        });
    }
}
