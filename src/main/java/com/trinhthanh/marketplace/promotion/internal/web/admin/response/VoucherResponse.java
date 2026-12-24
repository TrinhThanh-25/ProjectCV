package com.trinhthanh.marketplace.promotion.internal.web.admin.response;

import com.trinhthanh.marketplace.promotion.internal.service.VoucherStatus;
import com.trinhthanh.marketplace.promotion.internal.service.VoucherView;
import com.trinhthanh.marketplace.shared.money.Money;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Currency;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A Platform voucher with every term, how often it was used and its status now. */
public record VoucherResponse(
        UUID id,
        String kind,
        String code,
        String title,
        String discountType,
        long value,
        Money minSpend,
        @Nullable Money maxDiscount,
        @Nullable Integer usageLimit,
        int usedCount,
        Instant validFrom,
        Instant validUntil,
        VoucherStatus status,
        Instant createdAt) {

    public static VoucherResponse from(VoucherView v) {
        Currency currency = Currency.getInstance(v.currency());
        BigDecimal cap = v.maxDiscount();
        return new VoucherResponse(
                v.id(),
                Objects.requireNonNull(v.platformKind()), // set for every Platform voucher
                v.code(),
                v.title(),
                v.discountType(),
                v.value().longValueExact(),
                new Money(v.minSpend(), currency),
                cap == null ? null : new Money(cap, currency),
                v.usageLimit(),
                v.usedCount(),
                v.validFrom(),
                v.validUntil(),
                v.status(),
                v.createdAt());
    }
}
