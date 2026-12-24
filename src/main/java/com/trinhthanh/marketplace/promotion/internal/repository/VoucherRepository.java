package com.trinhthanh.marketplace.promotion.internal.repository;

import com.trinhthanh.marketplace.promotion.internal.entity.Voucher;
import com.trinhthanh.marketplace.promotion.internal.entity.enums.VoucherKind;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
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

    /** A code-only Platform voucher by its (uppercase) code. */
    @Query("""
            select v from Voucher v
            where v.kind = com.trinhthanh.marketplace.promotion.internal.entity.enums.VoucherKind.PLATFORM
              and v.platformKind = com.trinhthanh.marketplace.promotion.internal.entity.enums.PlatformKind.CODE_ONLY
              and v.code = :code
            """)
    Optional<Voucher> findCodeOnly(@Param("code") String code);

    /**
     * The Voucher wallet: active or upcoming global Platform vouchers plus the code-only ones the User claimed, soonest
     * ending first. Ticket 06 adds a {@code not exists} on Redemptions here.
     */
    @Query(nativeQuery = true, value = """
            select v.* from vouchers v
            where v.kind = 'PLATFORM' and v.deactivated_at is null and v.valid_until > :now
              and (v.platform_kind = 'GLOBAL'
                   or exists (select 1 from voucher_claims c where c.voucher_id = v.id and c.user_id = :userId))
            order by v.valid_until, v.id
            """)
    List<Voucher> wallet(@Param("userId") UUID userId, @Param("now") Instant now);

    /** Records a Claim unless the User already has it. Returns 1 for a new Claim and 0 for a repeat. */
    @Modifying
    @Query(nativeQuery = true, value = """
            insert into voucher_claims (id, voucher_id, user_id, created_at, updated_at)
            values (:id, :voucherId, :userId, :now, :now)
            on conflict (voucher_id, user_id) do nothing
            """)
    int claimIfAbsent(
            @Param("id") UUID id,
            @Param("voucherId") UUID voucherId,
            @Param("userId") UUID userId,
            @Param("now") Instant now);

    /** The active vouchers of these Shops (in their window, not deactivated), soonest ending first. */
    @Query("""
            select v from Voucher v
            where v.shopId in :shopIds and v.deactivatedAt is null
              and v.validFrom <= :now and v.validUntil > :now
            order by v.validUntil, v.id
            """)
    List<Voucher> activeOfShops(@Param("shopIds") Collection<UUID> shopIds, @Param("now") Instant now);

    /** Whether the User holds this Platform voucher: it is global, or they claimed it. Its status does not matter. */
    @Query(nativeQuery = true, value = """
            select exists (
              select 1 from vouchers v
              where v.id = :voucherId and v.kind = 'PLATFORM'
                and (v.platform_kind = 'GLOBAL'
                     or exists (select 1 from voucher_claims c where c.voucher_id = v.id and c.user_id = :userId)))
            """)
    boolean heldBy(@Param("userId") UUID userId, @Param("voucherId") UUID voucherId);
}
