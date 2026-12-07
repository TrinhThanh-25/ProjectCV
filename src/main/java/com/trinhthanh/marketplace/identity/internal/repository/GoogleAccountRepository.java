package com.trinhthanh.marketplace.identity.internal.repository;

import com.trinhthanh.marketplace.identity.internal.entity.GoogleAccount;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** The Linked Google accounts. */
public interface GoogleAccountRepository extends JpaRepository<GoogleAccount, UUID> {

    Optional<GoogleAccount> findByGoogleSub(String googleSub);

    Optional<GoogleAccount> findByUserId(UUID userId);
}
