package com.example.demo.promotion.repository;

import com.example.demo.promotion.entity.UserPlatformVoucher;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserPlatformVoucherRepository extends JpaRepository<UserPlatformVoucher, Long> {
    List<UserPlatformVoucher> findByUserId(Long userId);

    Optional<UserPlatformVoucher> findByUserIdAndId(Long userId, Long allocationId);

    List<UserPlatformVoucher> findByPlatformVoucherId(Long voucherId);
}
