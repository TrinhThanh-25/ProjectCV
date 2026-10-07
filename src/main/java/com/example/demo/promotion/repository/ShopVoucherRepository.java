package com.example.demo.promotion.repository;

import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.shop.enums.ShopStatus;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShopVoucherRepository extends JpaRepository<ShopVoucher, Long> {
    List<ShopVoucher> findByShopIdAndShopShopStatusAndValidUntilGreaterThanEqual(
            Long shopId,
            ShopStatus shopStatus,
            LocalDateTime validUntil);

    Optional<ShopVoucher> findByIdAndShopIdAndShopShopStatusAndValidUntilGreaterThanEqual(
            Long voucherId,
            Long shopId,
            ShopStatus shopStatus,
            LocalDateTime validUntil);

    Optional<ShopVoucher> findByIdAndShopIdAndShopShopStatusAndValidFromLessThanEqualAndValidUntilGreaterThanEqual(
            Long voucherId,
            Long shopId,
            ShopStatus shopStatus,
            LocalDateTime validFrom,
            LocalDateTime validUntil);
}
