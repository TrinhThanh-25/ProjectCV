package com.example.demo.promotion.repository;

import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.shop.enums.ShopStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShopVoucherRepository extends JpaRepository<ShopVoucher, Long> {
    List<ShopVoucher> findByShopIdAndShopShopStatus(Long shopId, ShopStatus shopStatus);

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
