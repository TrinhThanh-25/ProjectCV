package com.example.demo.promotion.repository;

import com.example.demo.promotion.entity.PlatformVoucherRedemption;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlatformVoucherRedemptionRepository extends JpaRepository<PlatformVoucherRedemption, Long> {
    List<PlatformVoucherRedemption> findByPlatformVoucherId(Long voucherId);
}
