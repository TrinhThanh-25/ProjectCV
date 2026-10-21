package com.example.demo.promotion.repository;

import com.example.demo.promotion.entity.PlatformVoucherRedemption;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlatformVoucherRedemptionRepository
    extends JpaRepository<PlatformVoucherRedemption, Long>
{
    Optional<PlatformVoucherRedemption> findByCheckoutId(Long checkoutId);

    long countByPlatformVoucherId(Long voucherId);
}
