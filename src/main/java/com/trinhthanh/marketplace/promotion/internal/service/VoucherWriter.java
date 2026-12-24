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
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * One attempt to write a Platform voucher, in one transaction. A unique violation rolls it back and surfaces to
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
        // Flush now so a unique violation happens here, inside the attempt, and not at commit.
        Voucher voucher = vouchers.saveAndFlush(Voucher.platform(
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
        return VoucherView.from(voucher, clock.instant());
    }

    /** Replaces the terms. The version check makes a racing edit a 409 {@code CONCURRENT_MODIFICATION}. */
    @Transactional
    VoucherView editPlatform(UUID id, VoucherDetails d) {
        Voucher voucher = find(id);
        if (voucher.isDeactivated()) {
            throw new DomainException(PromotionErrorCode.PROMOTION_VOUCHER_DEACTIVATED);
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
        Instant now = clock.instant();
        Voucher voucher = find(id);
        voucher.deactivate(now);
        vouchers.saveAndFlush(voucher);
    }

    private Voucher find(UUID id) {
        return vouchers.findByIdAndKind(id, VoucherKind.PLATFORM)
                .orElseThrow(() -> new ResourceNotFoundException(PromotionErrorCode.PROMOTION_VOUCHER_NOT_FOUND));
    }
}
