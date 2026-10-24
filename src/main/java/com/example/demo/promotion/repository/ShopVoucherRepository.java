package com.example.demo.promotion.repository;

import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.shop.enums.ShopStatus;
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

public interface ShopVoucherRepository extends JpaRepository<ShopVoucher, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<ShopVoucher> findForUpdateByIdAndShopId(Long voucherId, Long shopId);

    @Query("SELECT v FROM ShopVoucher v WHERE v.shop.id = :shopId AND v.shop.shopStatus = :status " +
        "AND (v.validUntil IS NULL OR v.validUntil >= :now) " +
        "AND (v.usageLimit IS NULL OR v.usageLimit > 0)")
    Page<ShopVoucher> findRetrievableByShopId(
        @Param("shopId") Long shopId, @Param("status") ShopStatus status,
        @Param("now") Instant now, Pageable pageable
    );

    Optional<ShopVoucher> findByIdAndShopIdAndShopShopStatus(
        Long voucherId,
        Long shopId,
        ShopStatus shopStatus
    );

    @Query(
        "SELECT voucher.id AS voucherId, COUNT(redemption.id) AS usedCount " +
            "FROM ShopVoucher voucher LEFT JOIN voucher.redemptions redemption " +
            "WHERE voucher.id IN :voucherIds GROUP BY voucher.id"
    )
    List<VoucherUsageCount> countRedemptionsByVoucherIds(
        @Param("voucherIds") List<Long> voucherIds
    );
}
