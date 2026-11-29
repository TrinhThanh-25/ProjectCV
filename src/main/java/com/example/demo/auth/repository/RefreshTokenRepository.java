package com.example.demo.auth.repository;

import com.example.demo.auth.entity.RefreshToken;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {
    // Select only the lock key: do not preload mutable token state before the session lock.
    @Query("SELECT token.session.id FROM RefreshToken token WHERE token.tokenHash = :hash")
    Optional<UUID> findSessionIdByTokenHash(@Param("hash") String hash);

    Optional<RefreshToken> findByTokenHashAndSessionId(String hash, UUID sessionId);
}
