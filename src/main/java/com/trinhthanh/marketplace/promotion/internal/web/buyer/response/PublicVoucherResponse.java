package com.trinhthanh.marketplace.promotion.internal.web.buyer.response;

import com.trinhthanh.marketplace.promotion.internal.service.VoucherView;
import com.trinhthanh.marketplace.shared.money.Money;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Currency;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A voucher as anyone may see it: its code, terms and window, never how often it was used or its limit. */
public record PublicVoucherResponse(
        UUID id,
        String code,
        String title,
        String discountType,
        long value,
        Money minSpend,
        @Nullable Money maxDiscount,
        Instant validFrom,
        Instant validUntil) {

    public static PublicVoucherResponse from(VoucherView v) {
        Currency currency = Currency.getInstance(v.currency());
        BigDecimal cap = v.maxDiscount();
        return new PublicVoucherResponse(
                v.id(),
                v.code(),
                v.title(),
                v.discountType(),
                v.value().longValueExact(),
                new Money(v.minSpend(), currency),
                cap == null ? null : new Money(cap, currency),
                v.validFrom(),
                v.validUntil());
    }
}
