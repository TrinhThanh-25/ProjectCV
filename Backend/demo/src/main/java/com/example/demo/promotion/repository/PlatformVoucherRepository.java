package com.example.demo.promotion.repository;

import com.example.demo.promotion.entity.PlatformVoucher;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlatformVoucherRepository extends JpaRepository<PlatformVoucher, Long> {
    List<PlatformVoucher> findByValidUntilGreaterThanEqual(LocalDateTime validUntil);

    Optional<PlatformVoucher> findByIdAndValidUntilGreaterThanEqual(
            Long voucherId,
            LocalDateTime validUntil);
}
