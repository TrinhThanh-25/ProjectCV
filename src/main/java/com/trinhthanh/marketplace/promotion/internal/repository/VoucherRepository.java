package com.trinhthanh.marketplace.promotion.internal.repository;

import com.trinhthanh.marketplace.promotion.internal.entity.Voucher;
import com.trinhthanh.marketplace.promotion.internal.entity.enums.VoucherKind;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/** Vouchers. */
public interface VoucherRepository extends JpaRepository<Voucher, UUID> {

    Page<Voucher> findByKind(VoucherKind kind, Pageable pageable);

    Optional<Voucher> findByIdAndKind(UUID id, VoucherKind kind);

    Page<Voucher> findByShopId(UUID shopId, Pageable pageable);

    Optional<Voucher> findByIdAndShopId(UUID id, UUID shopId);
}
