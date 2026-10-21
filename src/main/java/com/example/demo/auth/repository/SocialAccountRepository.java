package com.example.demo.auth.repository;

import com.example.demo.auth.entity.SocialAccount;
import com.example.demo.auth.enums.SocialProvider;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SocialAccountRepository extends JpaRepository<SocialAccount, Long> {
    @EntityGraph(attributePaths = { "user", "user.roles", "user.roles.permissions" })
    Optional<SocialAccount> findByProviderAndProviderUserId(
        SocialProvider provider,
        String providerUserId
    );
}
