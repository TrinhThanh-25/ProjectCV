package com.example.demo.promotion.repository;

import com.example.demo.promotion.entity.PlatformVoucher;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PlatformVoucherRepository extends JpaRepository<PlatformVoucher, Long> {
    List<PlatformVoucher> findByValidUntilIsNullOrValidUntilGreaterThanEqual(
        LocalDateTime validUntil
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
