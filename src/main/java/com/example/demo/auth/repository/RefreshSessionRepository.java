package com.example.demo.auth.repository;

import com.example.demo.auth.entity.RefreshSession;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshSessionRepository extends JpaRepository<RefreshSession, UUID> {
    Page<RefreshSession> findByUserIdAndRevokedAtIsNullAndExpiresAtAfter(
        Long userId, Instant now, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RefreshSession> findForUpdateById(UUID sessionId);

    // Acquire a user's session locks in a consistent order before multi-session revocation.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT session FROM RefreshSession session WHERE session.user.id = :userId ORDER BY session.id")
    List<RefreshSession> findAllForUpdateByUserId(@Param("userId") Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RefreshSession> findForUpdateByIdAndUserId(UUID sessionId, Long userId);

    // The database cascades token deletion, retaining token history until the session expires.
    @Modifying
    @Query("DELETE FROM RefreshSession session WHERE session.expiresAt <= :cutoff")
    int deleteExpiredSessions(@Param("cutoff") Instant cutoff);
}
