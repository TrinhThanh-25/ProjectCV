package com.example.demo.promotion.repository;

import com.example.demo.promotion.entity.UserPlatformVoucher;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserPlatformVoucherRepository extends JpaRepository<UserPlatformVoucher, Long> {
    @EntityGraph(attributePaths = "platformVoucher")
    List<UserPlatformVoucher> findByUserIdAndQuantityGreaterThan(Long userId, Integer quantity);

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
