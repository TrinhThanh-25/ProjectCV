package com.example.demo.promotion.repository;

import com.example.demo.promotion.entity.ShopVoucherRedemption;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShopVoucherRedemptionRepository extends JpaRepository<ShopVoucherRedemption, Long> {
    List<ShopVoucherRedemption> findByShopVoucherShopOwnerIdAndShopVoucherId(Long userId, Long voucherId);
}
