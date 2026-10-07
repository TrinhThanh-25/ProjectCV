package com.example.demo.promotion.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.demo.promotion.entity.UserPlatformVoucher;

public interface UserPlatformVoucherRepository extends JpaRepository<UserPlatformVoucher, Long> {
    Optional<UserPlatformVoucher> findByUserIdAndPlatformVoucherId(Long userId, Long platformVoucherId);

    Optional<UserPlatformVoucher> findByUserIdAndPlatformVoucherIdAndPlatformVoucherValidUntilGreaterThanEqual(
            Long userId,
            Long platformVoucherId,
            LocalDateTime validUntil);

    List<UserPlatformVoucher> findByUserIdAndPlatformVoucherValidUntilGreaterThanEqual(
            Long userId,
            LocalDateTime validUntil);
}
