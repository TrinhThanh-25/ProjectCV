package com.trinhthanh.marketplace.promotion.internal.service;

import com.trinhthanh.marketplace.identity.id.UserId;
import com.trinhthanh.marketplace.platform.api.IdempotencyApi;
import com.trinhthanh.marketplace.platform.api.IdempotentRequest;
import com.trinhthanh.marketplace.promotion.exception.PromotionErrorCode;
import com.trinhthanh.marketplace.promotion.internal.entity.Voucher;
import com.trinhthanh.marketplace.promotion.internal.entity.enums.DiscountType;
import com.trinhthanh.marketplace.promotion.internal.entity.enums.PlatformKind;
import com.trinhthanh.marketplace.promotion.internal.entity.enums.VoucherKind;
import com.trinhthanh.marketplace.promotion.internal.repository.VoucherRepository;
import com.trinhthanh.marketplace.shared.error.DomainException;
import com.trinhthanh.marketplace.shared.error.ResourceNotFoundException;
import com.trinhthanh.marketplace.shared.money.Money;
import java.time.Clock;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * One attempt to write a voucher, in one transaction. A unique violation rolls it back and surfaces to
 * {@link VoucherService}, which decides what it means.
 */
@Service
class VoucherWriter {

    private final VoucherRepository vouchers;
    private final IdempotencyApi idempotency;
    private final Clock clock;

    VoucherWriter(VoucherRepository vouchers, IdempotencyApi idempotency, Clock clock) {
        this.vouchers = vouchers;
        this.idempotency = idempotency;
        this.clock = clock;
    }

    /** With a {@code key}, a retry answers the first Voucher: the key is claimed in this transaction with the insert. */
    @Transactional
    VoucherView createPlatform(
            UserId admin, String kind, String code, VoucherDetails d, @Nullable IdempotentRequest key) {
        if (key == null) {
            return insert(kind, code, d);
        }
        return idempotency.execute(
                IdempotencyApi.scope(admin.value(), "platform-voucher-create"),
                key,
                VoucherView.class,
                () -> insert(kind, code, d));
    }

    private VoucherView insert(String kind, String code, VoucherDetails d) {
        return save(Voucher.platform(
                PlatformKind.valueOf(kind),
                code,
                Money.VND.getCurrencyCode(),
                d.title(),
                DiscountType.valueOf(d.discountType()),
                d.value(),
                d.minSpend(),
                d.maxDiscount(),
                d.usageLimit(),
                d.validFrom(),
                d.validUntil()));
    }

    /** Like {@link #createPlatform}, for the Seller's Shop. */
    @Transactional
    VoucherView createShop(UserId seller, UUID shopId, String code, VoucherDetails d, @Nullable IdempotentRequest key) {
        if (key == null) {
            return insertShop(shopId, code, d);
        }
        return idempotency.execute(
                IdempotencyApi.scope(seller.value(), "shop-voucher-create"),
                key,
                VoucherView.class,
                () -> insertShop(shopId, code, d));
    }

    private VoucherView insertShop(UUID shopId, String code, VoucherDetails d) {
        return save(Voucher.shop(
                shopId,
                code,
                Money.VND.getCurrencyCode(),
                d.title(),
                DiscountType.valueOf(d.discountType()),
                d.value(),
                d.minSpend(),
                d.maxDiscount(),
                d.usageLimit(),
                d.validFrom(),
                d.validUntil()));
    }

    private VoucherView save(Voucher voucher) {
        // Flush now so a unique violation happens here, inside the attempt, and not at commit.
        return VoucherView.from(vouchers.saveAndFlush(voucher), clock.instant());
    }

    /** Replaces the terms of a Voucher it has locked. */
    @Transactional
    VoucherView editPlatform(UUID id, VoucherDetails d) {
        return edit(lockedPlatform(id), d);
    }

    @Transactional
    VoucherView editShop(UUID shopId, UUID id, VoucherDetails d) {
        return edit(lockedShop(shopId, id), d);
    }

    /**
     * The row is locked before it is read, so a Redemption cannot move {@code used_count} between the checks below
     * and the write: a locked term changes only while no Redemption exists (ADR-0029: "or the row is locked first").
     */
    private VoucherView edit(Voucher voucher, VoucherDetails d) {
        if (voucher.isDeactivated()) {
            throw new DomainException(PromotionErrorCode.PROMOTION_VOUCHER_DEACTIVATED);
        }
        @Nullable Integer limit = d.usageLimit();
        if (limit != null && limit < voucher.getUsedCount()) {
            throw new DomainException(PromotionErrorCode.PROMOTION_USAGE_LIMIT_BELOW_USED);
        }
        if (voucher.getUsedCount() > 0
                && !voucher.keepsMoneyTerms(
                        DiscountType.valueOf(d.discountType()),
                        d.value(),
                        d.minSpend(),
                        d.maxDiscount(),
                        d.validUntil())) {
            throw new DomainException(PromotionErrorCode.PROMOTION_TERMS_LOCKED);
        }
        voucher.edit(
                d.title(),
                DiscountType.valueOf(d.discountType()),
                d.value(),
                d.minSpend(),
                d.maxDiscount(),
                d.usageLimit(),
                d.validFrom(),
                d.validUntil());
        return VoucherView.from(vouchers.saveAndFlush(voucher), clock.instant());
    }

    /** Deactivation is guarded by the entity: a repeat keeps the first time and changes nothing. */
    @Transactional
    void deactivatePlatform(UUID id) {
        deactivate(findPlatform(id));
    }

    @Transactional
    void deactivateShop(UUID shopId, UUID id) {
        deactivate(findShop(shopId, id));
    }

    private void deactivate(Voucher voucher) {
        voucher.deactivate(clock.instant());
        vouchers.saveAndFlush(voucher);
    }

    private Voucher lockedShop(UUID shopId, UUID id) {
        return vouchers.findForUpdate(id)
                .filter(v -> shopId.equals(v.getShopId()))
                .orElseThrow(() -> new ResourceNotFoundException(PromotionErrorCode.PROMOTION_VOUCHER_NOT_FOUND));
    }

    private Voucher lockedPlatform(UUID id) {
        return vouchers.findForUpdate(id)
                .filter(v -> v.getKind() == VoucherKind.PLATFORM)
                .orElseThrow(() -> new ResourceNotFoundException(PromotionErrorCode.PROMOTION_VOUCHER_NOT_FOUND));
    }

    /** A Voucher of another Shop, or a Platform voucher, is as absent as an unknown ID. */
    private Voucher findShop(UUID shopId, UUID id) {
        return vouchers.findByIdAndShopId(id, shopId)
                .orElseThrow(() -> new ResourceNotFoundException(PromotionErrorCode.PROMOTION_VOUCHER_NOT_FOUND));
    }

    private Voucher findPlatform(UUID id) {
        return vouchers.findByIdAndKind(id, VoucherKind.PLATFORM)
                .orElseThrow(() -> new ResourceNotFoundException(PromotionErrorCode.PROMOTION_VOUCHER_NOT_FOUND));
    }
}
