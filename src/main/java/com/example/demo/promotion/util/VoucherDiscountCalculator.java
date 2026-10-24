package com.example.demo.promotion.util;

import com.example.demo.promotion.enums.DiscountType;
import java.math.BigDecimal;
import java.math.RoundingMode;

public final class VoucherDiscountCalculator {

    private VoucherDiscountCalculator() {}

    public static BigDecimal calculate(
        BigDecimal subtotal,
        DiscountType type,
        BigDecimal value,
        BigDecimal minimumSpend,
        BigDecimal maximumDiscount
    ) {
        if (
            !VoucherUtils.meetsMinimumSpend(subtotal, minimumSpend) ||
            type == null ||
            value == null ||
            value.signum() < 0 ||
            (maximumDiscount != null && maximumDiscount.signum() < 0)
        ) {
            return BigDecimal.ZERO;
        }
        BigDecimal discount =
            type == DiscountType.PERCENTAGE
                ? subtotal.multiply(value).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
                : value;
        if (maximumDiscount != null) {
            discount = discount.min(maximumDiscount);
        }
        return discount.min(subtotal).max(BigDecimal.ZERO);
    }
}
