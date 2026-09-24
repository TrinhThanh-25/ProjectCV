package com.example.demo.promotion.repository;

import com.example.demo.promotion.entity.ShopVoucher;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShopVoucherRepository extends JpaRepository<ShopVoucher, Long> {
    List<ShopVoucher> findByShopId(Long shopId);

    Optional<ShopVoucher> findByIdAndShopId(Long voucherId, Long shopId);

    List<ShopVoucher> findByShopOwnerId(Long userId);

    Optional<ShopVoucher> findByShopOwnerIdAndId(Long userId, Long voucherId);
}
