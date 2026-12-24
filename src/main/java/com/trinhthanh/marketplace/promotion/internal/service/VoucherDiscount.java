package com.trinhthanh.marketplace.promotion.internal.service;

import com.trinhthanh.marketplace.promotion.internal.entity.enums.DiscountType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.jspecify.annotations.Nullable;

/** The pure discount rule: a Voucher's terms applied to a base amount, in whole dong (vouchers NFR 6). */
final class VoucherDiscount {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private VoucherDiscount() {}

    /**
     * The discount on {@code base}: 0 when the base is not above 0 or below the minimum spend; otherwise the fixed amount
     * or the percentage rounded down, capped by the maximum discount and then by the base.
     */
    static BigDecimal of(
            DiscountType type,
            BigDecimal value,
            BigDecimal minSpend,
            @Nullable BigDecimal maxDiscount,
            BigDecimal base) {
        if (base.signum() <= 0 || base.compareTo(minSpend) < 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal discount = type == DiscountType.PERCENTAGE
                ? base.multiply(value).divide(HUNDRED, 0, RoundingMode.DOWN)
                : value.setScale(0, RoundingMode.DOWN);
        if (maxDiscount != null) {
            discount = discount.min(maxDiscount.setScale(0, RoundingMode.DOWN));
        }
        return discount.min(base);
    }
}
