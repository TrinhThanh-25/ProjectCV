package com.trinhthanh.marketplace.promotion.internal.service;

import com.trinhthanh.marketplace.promotion.internal.entity.Voucher;
import com.trinhthanh.marketplace.promotion.internal.entity.enums.PlatformKind;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A Voucher as the web layer sees it: no entity leaves the service layer. */
public record VoucherView(
        UUID id,
        String kind,
        @Nullable String platformKind,
        String code,
        String title,
        String discountType,
        BigDecimal value,
        BigDecimal minSpend,
        @Nullable BigDecimal maxDiscount,
        String currency,
        @Nullable Integer usageLimit,
        int usedCount,
        Instant validFrom,
        Instant validUntil,
        VoucherStatus status,
        Instant createdAt) {

    static VoucherView from(Voucher v, Instant now) {
        PlatformKind platformKind = v.getPlatformKind();
        return new VoucherView(
                v.getId(),
                v.getKind().name(),
                platformKind == null ? null : platformKind.name(),
                v.getCode(),
                v.getTitle(),
                v.getDiscountType().name(),
                v.getDiscountValue(),
                v.getMinSpend(),
                v.getMaxDiscount(),
                v.getCurrency(),
                v.getUsageLimit(),
                v.getUsedCount(),
                v.getValidFrom(),
                v.getValidUntil(),
                statusAt(v, now),
                v.getCreatedAt());
    }

    private static VoucherStatus statusAt(Voucher v, Instant now) {
        if (v.isDeactivated()) {
            return VoucherStatus.DEACTIVATED;
        }
        if (now.isBefore(v.getValidFrom())) {
            return VoucherStatus.UPCOMING;
        }
        return now.isBefore(v.getValidUntil()) ? VoucherStatus.ACTIVE : VoucherStatus.EXPIRED;
    }
}
