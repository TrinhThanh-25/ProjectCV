package com.example.demo.promotion.repository;

import com.example.demo.promotion.entity.PlatformVoucher;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PlatformVoucherRepository extends JpaRepository<PlatformVoucher, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PlatformVoucher> findForUpdateById(Long voucherId);

    Page<PlatformVoucher> findByValidUntilIsNullOrValidUntilGreaterThanEqual(
        Instant validUntil, Pageable pageable
    );

    @Query(
        "SELECT voucher.id AS voucherId, COUNT(redemption.id) AS usedCount " +
            "FROM PlatformVoucher voucher LEFT JOIN voucher.redemptions redemption " +
            "WHERE voucher.id IN :voucherIds GROUP BY voucher.id"
    )
    List<VoucherUsageCount> countRedemptionsByVoucherIds(
        @Param("voucherIds") List<Long> voucherIds
    );
}
