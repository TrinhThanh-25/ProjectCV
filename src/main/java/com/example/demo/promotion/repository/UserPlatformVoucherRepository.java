package com.example.demo.promotion.repository;

import com.example.demo.promotion.entity.UserPlatformVoucher;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserPlatformVoucherRepository extends JpaRepository<UserPlatformVoucher, Long> {
    @EntityGraph(attributePaths="platformVoucher")
    java.util.List<UserPlatformVoucher> findByUserIdAndPlatformVoucherIdIn(Long userId, java.util.List<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<UserPlatformVoucher> findForUpdateByUserIdAndPlatformVoucherId(
        Long userId,
        Long platformVoucherId
    );

    @EntityGraph(attributePaths = "platformVoucher")
    @Query("SELECT a FROM UserPlatformVoucher a WHERE a.user.id = :userId AND a.quantity > 0 " +
        "AND (a.platformVoucher.validUntil IS NULL OR a.platformVoucher.validUntil > :now)")
    Page<UserPlatformVoucher> findRetrievableByUserId(
        @Param("userId") Long userId, @Param("now") Instant now, Pageable pageable
    );

    @EntityGraph(attributePaths = "platformVoucher")
    Optional<UserPlatformVoucher> findByUserIdAndPlatformVoucherIdAndQuantityGreaterThan(
        Long userId,
        Long platformVoucherId,
        Integer quantity
    );

    @EntityGraph(attributePaths = "platformVoucher")
    Optional<UserPlatformVoucher> findByUserIdAndPlatformVoucherId(
        Long userId,
        Long platformVoucherId
    );
}
