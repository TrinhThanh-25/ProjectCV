package com.trinhthanh.marketplace.promotion.internal.repository;

import com.trinhthanh.marketplace.promotion.internal.entity.Voucher;
import com.trinhthanh.marketplace.promotion.internal.entity.enums.VoucherKind;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Vouchers. */
public interface VoucherRepository extends JpaRepository<Voucher, UUID> {

    Page<Voucher> findByKind(VoucherKind kind, Pageable pageable);

    Optional<Voucher> findByIdAndKind(UUID id, VoucherKind kind);

    Page<Voucher> findByShopId(UUID shopId, Pageable pageable);

    Optional<Voucher> findByIdAndShopId(UUID id, UUID shopId);

    /**
     * One keyset page of the global Platform vouchers a Buyer may see, by {@code (validUntil, id)}: the ones in their
     * window now, or with {@code upcoming} the ones that have not begun. Deactivated ones never show.
     */
    @Query("""
            select v from Voucher v
            where v.kind = com.trinhthanh.marketplace.promotion.internal.entity.enums.VoucherKind.PLATFORM
              and v.platformKind = com.trinhthanh.marketplace.promotion.internal.entity.enums.PlatformKind.GLOBAL
              and v.deactivatedAt is null and v.validUntil > :now
              and ((:upcoming = true and v.validFrom > :now) or (:upcoming = false and v.validFrom <= :now))
              and (v.validUntil > :afterUntil or (v.validUntil = :afterUntil and v.id > :afterId))
            order by v.validUntil, v.id
            """)
    List<Voucher> globalFeed(
            @Param("now") Instant now,
            @Param("upcoming") boolean upcoming,
            @Param("afterUntil") Instant afterUntil,
            @Param("afterId") UUID afterId,
            Limit limit);

    /** As {@link #globalFeed}, for one Shop's vouchers. */
    @Query("""
            select v from Voucher v
            where v.shopId = :shopId
              and v.deactivatedAt is null and v.validUntil > :now
              and ((:upcoming = true and v.validFrom > :now) or (:upcoming = false and v.validFrom <= :now))
              and (v.validUntil > :afterUntil or (v.validUntil = :afterUntil and v.id > :afterId))
            order by v.validUntil, v.id
            """)
    List<Voucher> shopFeed(
            @Param("shopId") UUID shopId,
            @Param("now") Instant now,
            @Param("upcoming") boolean upcoming,
            @Param("afterUntil") Instant afterUntil,
            @Param("afterId") UUID afterId,
            Limit limit);
}
