package com.example.demo.promotion.repository;

import com.example.demo.promotion.entity.ShopVoucherRedemption;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShopVoucherRedemptionRepository
    extends JpaRepository<ShopVoucherRedemption, Long>
{
    Optional<ShopVoucherRedemption> findByOrderId(Long orderId);

    long countByShopVoucherId(Long voucherId);
}
