package com.trinhthanh.marketplace.user.internal.repository;

import com.trinhthanh.marketplace.user.internal.entity.RefreshToken;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Refresh tokens, found by the hash of the token a client presents. */
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {}
